package com.ilyasse.foodordering.order.bootstrap

import com.ilyasse.foodordering.common.domain.valueobject.CustomerId
import com.ilyasse.foodordering.common.domain.valueobject.Money
import com.ilyasse.foodordering.common.domain.valueobject.OrderApprovalStatus
import com.ilyasse.foodordering.common.domain.valueobject.OrderStatus
import com.ilyasse.foodordering.common.domain.valueobject.PaymentStatus
import com.ilyasse.foodordering.common.domain.valueobject.RestaurantId
import com.ilyasse.foodordering.common.test.NoKafka
import com.ilyasse.foodordering.kafka.order.avro.model.PaymentRequestAvroModel
import com.ilyasse.foodordering.kafka.order.avro.model.RestaurantApprovalRequestAvroModel
import com.ilyasse.foodordering.order.application.outbox.payment.PaymentRequestPayload
import com.ilyasse.foodordering.order.application.port.output.persistence.OrderRepository
import com.ilyasse.foodordering.order.application.saga.payment.HandlePaymentResponseUseCase
import com.ilyasse.foodordering.order.application.saga.payment.PaymentSagaStore
import com.ilyasse.foodordering.order.application.saga.payment.dto.PaymentResponse
import com.ilyasse.foodordering.order.application.saga.restaurantapproval.HandleRestaurantApprovalResponseUseCase
import com.ilyasse.foodordering.order.application.saga.restaurantapproval.dto.RestaurantApprovalResponse
import com.ilyasse.foodordering.order.domain.entity.Order
import com.ilyasse.foodordering.order.domain.entity.OrderItem
import com.ilyasse.foodordering.order.domain.valueobject.Product
import com.ilyasse.foodordering.order.domain.valueobject.ProductId
import com.ilyasse.foodordering.saga.SagaStatus
import io.confluent.kafka.serializers.KafkaAvroDeserializer
import org.apache.avro.specific.SpecificRecord
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.whenever
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.dao.DataAccessException
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean
import org.springframework.transaction.support.TransactionTemplate
import org.testcontainers.junit.jupiter.Container
import org.testcontainers.junit.jupiter.Testcontainers
import org.testcontainers.postgresql.PostgreSQLContainer
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.util.UUID
import java.util.concurrent.CyclicBarrier
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit.SECONDS
import kotlin.time.Clock

/**
 * The order saga on a real PostgreSQL: the saga state is in payment_saga and
 * restaurant_approval_saga, and each request is an event of `outbox_event`, which stays empty. No Debezium here: a
 * trigger copies the inserts of `outbox_event` to a table the tests read.
 */
@SpringBootTest(
    properties = [
        NoKafka.BOOTSTRAP_SERVERS,
        "kafka-config.schema-registry-url=mock://order-cdc-outbox", // Confluent's in-memory registry
        "kafka-consumer-config.auto-startup=false",
        "spring.ai.openai.api-key=not-used",
        "spring.jpa.show-sql=false",
        // The order migrations, plus an empty stand-in for the restaurant view that Hibernate validates.
        "spring.flyway.locations=classpath:db/migration,classpath:db/test-stubs",
    ]
)
@Testcontainers(disabledWithoutDocker = true)
@DisplayName("The order saga and its outbox_event rows")
class OrderCdcOutboxIT {

    @Autowired
    private lateinit var paymentResponseUseCase: HandlePaymentResponseUseCase

    @Autowired
    private lateinit var approvalResponseUseCase: HandleRestaurantApprovalResponseUseCase

    @Autowired
    private lateinit var paymentSagaStore: PaymentSagaStore

    @Autowired
    private lateinit var transactionTemplate: TransactionTemplate

    @Autowired
    private lateinit var jdbcClient: JdbcClient

    // A spy, so the race test can hold both transactions right after their "already processed?" check.
    @MockitoSpyBean
    private lateinit var orderRepository: OrderRepository

    private val sagaId = UUID.randomUUID()
    private val order = Order(
        customerId = CustomerId(UUID.randomUUID()),
        restaurantId = RestaurantId(UUID.randomUUID()),
        streetAddress = null,
        price = Money("100.00"),
        orderItems = listOf(
            OrderItem(Product(ProductId(UUID.randomUUID())), quantity = 2, price = Money("50.00"), subTotal = Money("100.00")),
        ),
    ).apply { initializeOrder() }

    private data class Event(val topic: String, val key: String, val type: String, val value: SpecificRecord)

    @BeforeEach
    fun createOrder() {
        jdbcClient.sql(
            """
            CREATE TABLE IF NOT EXISTS "order".inserted_event (position serial, LIKE "order".outbox_event);
            CREATE OR REPLACE FUNCTION "order".copy_event() RETURNS trigger LANGUAGE plpgsql AS ${'$'}${'$'}
            BEGIN
                INSERT INTO "order".inserted_event (id, aggregatetype, aggregateid, type, payload, traceparent, created_at)
                VALUES (NEW.id, NEW.aggregatetype, NEW.aggregateid, NEW.type, NEW.payload, NEW.traceparent, NEW.created_at);
                RETURN NULL;
            END ${'$'}${'$'};
            CREATE OR REPLACE TRIGGER copy_event AFTER INSERT ON "order".outbox_event
                FOR EACH ROW EXECUTE FUNCTION "order".copy_event();
            """
        ).update()
        orderRepository.save(order)
    }

    @Test
    fun `a saga approved writes its two requests to outbox_event and its state to the saga tables`() {
        startSaga()
        paymentResponseUseCase.paymentCompleted(paymentResponse(PaymentStatus.COMPLETED))
        approvalResponseUseCase.orderApproved(approvalResponse(OrderApprovalStatus.APPROVED))

        val events = insertedEvents()
        assertThat(events.map { it.topic to it.type })
            .containsExactly("payment-request" to "PENDING", "restaurant-approval-request" to "PAID")
        assertThat(events).allSatisfy { assertThat(it.key).isEqualTo(sagaId.toString()) }
        val payment = events[0].value as PaymentRequestAvroModel
        assertThat(payment.sagaId).isEqualTo(sagaId)
        assertThat(payment.orderId).isEqualTo(order.id.value)
        assertThat(payment.paymentOrderStatus.name).isEqualTo("PENDING")
        val approval = events[1].value as RestaurantApprovalRequestAvroModel
        assertThat(approval.orderId).isEqualTo(order.id.value)
        assertThat(approval.products).hasSize(1)

        assertThat(orderStatus()).isEqualTo(OrderStatus.APPROVED)
        assertThat(sagaStatuses("payment_saga")).containsExactly(SagaStatus.SUCCEEDED)
        assertThat(sagaStatuses("restaurant_approval_saga")).containsExactly(SagaStatus.SUCCEEDED)
        assertThat(count("outbox_event")).isZero()
    }

    @Test
    fun `a saga rejected writes the refund as a new event`() {
        startSaga()
        paymentResponseUseCase.paymentCompleted(paymentResponse(PaymentStatus.COMPLETED))
        approvalResponseUseCase.orderRejected(approvalResponse(OrderApprovalStatus.REJECTED))
        paymentResponseUseCase.paymentRefunded(paymentResponse(PaymentStatus.CANCELLED))

        val events = insertedEvents()
        assertThat(events.map { it.topic to it.type }).containsExactly(
            "payment-request" to "PENDING",
            "restaurant-approval-request" to "PAID",
            "payment-request" to "CANCELLED",
        )
        assertThat((events[2].value as PaymentRequestAvroModel).paymentOrderStatus.name).isEqualTo("CANCELLED")
        assertThat(orderStatus()).isEqualTo(OrderStatus.CANCELLED)
        assertThat(sagaStatuses("payment_saga")).containsExactly(SagaStatus.COMPENSATED)
        assertThat(sagaStatuses("restaurant_approval_saga")).containsExactly(SagaStatus.COMPENSATED)
    }

    @Test
    fun `a payment response handled twice at the same time pays the order once and writes one approval request`() {
        startSaga()
        val barrier = CyclicBarrier(2)
        doAnswer { invocation ->
            barrier.await(10, SECONDS)
            invocation.callRealMethod()
        }.whenever(orderRepository).findById(order.id)

        val executor = Executors.newFixedThreadPool(2)
        val failures = try {
            List(2) { executor.submit<Throwable?> { runCatching { paymentResponseUseCase.paymentCompleted(paymentResponse(PaymentStatus.COMPLETED)) }.exceptionOrNull() } }
                .mapNotNull { it.get(30, SECONDS) }
        } finally {
            executor.shutdownNow()
        }

        // The loser fails on restaurant_approval_saga's unique index or payment_saga's version: the Kafka listener
        // skips both (logDuplicateOrRethrow), and its event is rolled back with the rest.
        assertThat(failures).hasSize(1)
        assertThat(failures.single()).isInstanceOf(DataAccessException::class.java)
        assertThat(orderStatus()).isEqualTo(OrderStatus.PAID)
        assertThat(insertedEvents().map { it.type }).containsExactly("PENDING", "PAID")
        assertThat(sagaStatuses("payment_saga")).containsExactly(SagaStatus.PROCESSING)
        assertThat(sagaStatuses("restaurant_approval_saga")).containsExactly(SagaStatus.PROCESSING)
    }

    /** What CreateOrderTransaction does after it saved the order. */
    private fun startSaga() = transactionTemplate.executeWithoutResult {
        paymentSagaStore.start(sagaId, OrderStatus.PENDING, paymentRequest())
    }

    private fun paymentRequest() = PaymentRequestPayload(
        orderId = order.id.value.toString(),
        customerId = order.customerId.value.toString(),
        price = order.price.amount,
        createdAt = ZonedDateTime.now(ZoneOffset.UTC),
        paymentOrderStatus = "PENDING",
    )

    private fun orderStatus(): OrderStatus =
        jdbcClient.sql("""SELECT order_status FROM "order".orders WHERE id = ?""")
            .param(order.id.value)
            .query { row, _ -> OrderStatus.valueOf(row.getString("order_status")) }
            .single()

    private fun sagaStatuses(table: String): List<SagaStatus> =
        jdbcClient.sql("""SELECT saga_status FROM "order".$table WHERE saga_id = ?""")
            .param(sagaId)
            .query { row, _ -> SagaStatus.valueOf(row.getString("saga_status")) }
            .list()

    private fun count(table: String): Int =
        jdbcClient.sql("""SELECT count(*) FROM "order".$table""").query(Int::class.java).single()

    /** The events of this test's saga, in insert order, read back as the consumers would. */
    private fun insertedEvents(): List<Event> =
        KafkaAvroDeserializer().use { deserializer ->
            deserializer.configure(
                mapOf("schema.registry.url" to "mock://order-cdc-outbox", "specific.avro.reader" to true), false,
            )
            jdbcClient.sql("""SELECT * FROM "order".inserted_event WHERE aggregateid = ? ORDER BY position""")
                .param(sagaId.toString())
                .query { row, _ ->
                    val topic = row.getString("aggregatetype")
                    Event(
                        topic = topic,
                        key = row.getString("aggregateid"),
                        type = row.getString("type"),
                        value = deserializer.deserialize(topic, row.getBytes("payload")) as SpecificRecord,
                    )
                }.list()
        }

    private fun paymentResponse(status: PaymentStatus) = PaymentResponse(
        id = UUID.randomUUID().toString(),
        sagaId = sagaId.toString(),
        orderId = order.id.value.toString(),
        paymentId = UUID.randomUUID().toString(),
        customerId = order.customerId.value.toString(),
        price = order.price.amount,
        createdAt = Clock.System.now(),
        paymentStatus = status,
        failureMessages = mutableListOf(),
    )

    private fun approvalResponse(status: OrderApprovalStatus) = RestaurantApprovalResponse(
        id = UUID.randomUUID().toString(),
        sagaId = sagaId.toString(),
        orderId = order.id.value.toString(),
        restaurantId = order.restaurantId.value.toString(),
        createdAt = Clock.System.now(),
        orderApprovalStatus = status,
        failureMessages = mutableListOf(),
    )

    companion object {
        @Container
        @JvmStatic
        val postgres: PostgreSQLContainer = PostgreSQLContainer("postgres:18-alpine")
            .withUrlParam("currentSchema", "order")
            .withUrlParam("stringtype", "unspecified")

        @DynamicPropertySource
        @JvmStatic
        fun datasource(registry: DynamicPropertyRegistry) {
            registry.add("spring.datasource.url", postgres::getJdbcUrl)
            registry.add("spring.datasource.username", postgres::getUsername)
            registry.add("spring.datasource.password", postgres::getPassword)
        }
    }
}
