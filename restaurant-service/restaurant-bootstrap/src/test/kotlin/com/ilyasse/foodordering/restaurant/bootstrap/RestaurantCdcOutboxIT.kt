package com.ilyasse.foodordering.restaurant.bootstrap

import com.ilyasse.foodordering.common.domain.valueobject.OrderApprovalStatus
import com.ilyasse.foodordering.common.domain.valueobject.RestaurantOrderStatus
import com.ilyasse.foodordering.common.test.NoKafka
import com.ilyasse.foodordering.kafka.order.avro.model.RestaurantApprovalResponseAvroModel
import com.ilyasse.foodordering.restaurant.application.outbox.order.OrderOutboxCleaner
import com.ilyasse.foodordering.restaurant.application.outbox.order.OrderOutboxRelay
import com.ilyasse.foodordering.restaurant.application.port.output.persistence.RestaurantRepository
import com.ilyasse.foodordering.restaurant.application.usecase.restaurantapproval.HandleRestaurantApprovalRequestUseCase
import com.ilyasse.foodordering.restaurant.application.usecase.restaurantapproval.dto.ProductDTO
import com.ilyasse.foodordering.restaurant.application.usecase.restaurantapproval.dto.RestaurantApprovalRequest
import io.confluent.kafka.serializers.KafkaAvroDeserializer
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.whenever
import org.springframework.beans.factory.ObjectProvider
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.dao.DataAccessException
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean
import org.testcontainers.junit.jupiter.Container
import org.testcontainers.junit.jupiter.Testcontainers
import org.testcontainers.postgresql.PostgreSQLContainer
import java.math.BigDecimal
import java.sql.SQLException
import java.util.UUID
import java.util.concurrent.CyclicBarrier
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit.SECONDS
import kotlin.time.Clock

/**
 * The approval requests with `outbox.publisher: cdc`, on a real PostgreSQL with the seed data: each response is kept in
 * order_saga, and its message is written to `outbox_event`, which stays empty. A request delivered again is decided at
 * most once. No Debezium here: a trigger copies the inserts of `outbox_event` to a table the tests read.
 */
@SpringBootTest(
    properties = [
        NoKafka.BOOTSTRAP_SERVERS,
        "kafka-config.schema-registry-url=mock://restaurant-cdc-outbox", // Confluent's in-memory registry
        "kafka-consumer-config.auto-startup=false",
        "outbox.publisher=cdc",
        "spring.jpa.show-sql=false",
        "spring.flyway.locations=classpath:db/migration,classpath:db/seed-data",
    ]
)
@Testcontainers(disabledWithoutDocker = true)
@DisplayName("Approval requests and their outbox_event rows")
class RestaurantCdcOutboxIT {

    @Autowired
    private lateinit var handleRestaurantApprovalRequestUseCase: HandleRestaurantApprovalRequestUseCase

    @Autowired
    private lateinit var relay: ObjectProvider<OrderOutboxRelay>

    @Autowired
    private lateinit var cleaner: ObjectProvider<OrderOutboxCleaner>

    @Autowired
    private lateinit var jdbcClient: JdbcClient

    // A spy, so the race test can hold both transactions right after their "already answered?" check.
    @MockitoSpyBean
    private lateinit var restaurantRepository: RestaurantRepository

    private val sagaId = UUID.randomUUID()
    private val orderId = UUID.randomUUID()

    private data class Event(val topic: String, val key: String, val type: String, val value: RestaurantApprovalResponseAvroModel)

    @BeforeEach
    fun copyTheInserts() {
        jdbcClient.sql(
            """
            CREATE TABLE IF NOT EXISTS restaurant.inserted_event (position serial, LIKE restaurant.outbox_event);
            CREATE OR REPLACE FUNCTION restaurant.copy_event() RETURNS trigger LANGUAGE plpgsql AS ${'$'}${'$'}
            BEGIN
                INSERT INTO restaurant.inserted_event (id, aggregatetype, aggregateid, type, payload, traceparent, created_at)
                VALUES (NEW.id, NEW.aggregatetype, NEW.aggregateid, NEW.type, NEW.payload, NEW.traceparent, NEW.created_at);
                RETURN NULL;
            END ${'$'}${'$'};
            CREATE OR REPLACE TRIGGER copy_event AFTER INSERT ON restaurant.outbox_event
                FOR EACH ROW EXECUTE FUNCTION restaurant.copy_event();
            """
        ).update()
    }

    @Test
    fun `an approval writes its response to order_saga and outbox_event, and nothing to order_outbox`() {
        handleRestaurantApprovalRequestUseCase.approveOrder(approvalRequest())

        val event = insertedEvents().single()
        assertThat(event.topic).isEqualTo("restaurant-approval-response")
        assertThat(event.key).isEqualTo(sagaId.toString())
        assertThat(event.type).isEqualTo("APPROVED")
        assertThat(event.value.sagaId).isEqualTo(sagaId)
        assertThat(event.value.orderId).isEqualTo(orderId)
        assertThat(event.value.orderApprovalStatus.name).isEqualTo("APPROVED")
        assertDecidedOnce(OrderApprovalStatus.APPROVED)
        assertThat(count("outbox_event")).isZero()
        assertThat(count("order_outbox WHERE saga_id = '$sagaId'")).isZero()
    }

    @Test
    fun `a rejection carries its reasons`() {
        handleRestaurantApprovalRequestUseCase.approveOrder(approvalRequest(price = "90.00"))

        val event = insertedEvents().single()
        assertThat(event.type).isEqualTo("REJECTED")
        assertThat(event.value.failureMessages).containsExactly("Price total is not correct for order: $orderId")
        assertDecidedOnce(OrderApprovalStatus.REJECTED)
    }

    @Test
    fun `a request delivered again writes the same response again without deciding twice`() {
        handleRestaurantApprovalRequestUseCase.approveOrder(approvalRequest())
        handleRestaurantApprovalRequestUseCase.approveOrder(approvalRequest())

        val events = insertedEvents()
        assertThat(events).hasSize(2)
        assertThat(events.map { it.value.orderApprovalStatus.name }).containsOnly("APPROVED")
        assertDecidedOnce(OrderApprovalStatus.APPROVED)
    }

    @Test
    fun `two copies of a request at the same time decide once, the second fails on order_saga's unique index`() {
        val barrier = CyclicBarrier(2)
        doAnswer { invocation ->
            barrier.await(10, SECONDS)
            invocation.callRealMethod()
        }.whenever(restaurantRepository).findRestaurantInformation(any())

        val executor = Executors.newFixedThreadPool(2)
        val failures = try {
            List(2) { executor.submit<Throwable?> { runCatching { handleRestaurantApprovalRequestUseCase.approveOrder(approvalRequest()) }.exceptionOrNull() } }
                .mapNotNull { it.get(30, SECONDS) }
        } finally {
            executor.shutdownNow()
        }

        assertThat(failures).hasSize(1)
        assertThat(failures.single()).isInstanceOf(DataIntegrityViolationException::class.java)
        assertThat(((failures.single() as DataAccessException).rootCause as? SQLException)?.sqlState).isEqualTo("23505")
        assertThat(insertedEvents()).hasSize(1)
        assertDecidedOnce(OrderApprovalStatus.APPROVED)
    }

    // The previous release, or an instance with the relay, answered: its row waits in order_outbox for the relay.
    @Test
    fun `a request answered in order_outbox and not sent yet is not decided twice`() {
        handleRestaurantApprovalRequestUseCase.approveOrder(approvalRequest())
        jdbcClient.sql(
            """
            INSERT INTO restaurant.order_outbox (id, saga_id, created_at, type, payload, outbox_status, approval_status, version)
            SELECT gen_random_uuid(), saga_id, created_at, type, payload, 'STARTED', approval_status, 0
            FROM restaurant.order_saga WHERE saga_id = ?
            """
        ).param(sagaId).update()
        jdbcClient.sql("DELETE FROM restaurant.order_saga WHERE saga_id = ?").param(sagaId).update()

        handleRestaurantApprovalRequestUseCase.approveOrder(approvalRequest())

        assertThat(insertedEvents()).hasSize(2)
        assertThat(sagaRows()).isEmpty()
        assertThat(approvalStatuses()).containsExactly(OrderApprovalStatus.APPROVED)
    }

    @Test
    fun `the relay and the cleaner do not exist`() {
        assertThat(relay.ifAvailable).isNull()
        assertThat(cleaner.ifAvailable).isNull()
    }

    private fun assertDecidedOnce(status: OrderApprovalStatus) {
        assertThat(approvalStatuses()).containsExactly(status)
        assertThat(sagaRows()).containsExactly(status)
    }

    private fun approvalStatuses(): List<OrderApprovalStatus> =
        jdbcClient.sql("SELECT status FROM restaurant.order_approval WHERE order_id = ?")
            .param(orderId)
            .query { row, _ -> OrderApprovalStatus.valueOf(row.getString("status")) }
            .list()

    private fun sagaRows(): List<OrderApprovalStatus> =
        jdbcClient.sql("SELECT approval_status FROM restaurant.order_saga WHERE saga_id = ?")
            .param(sagaId)
            .query { row, _ -> OrderApprovalStatus.valueOf(row.getString("approval_status")) }
            .list()

    private fun count(tableAndCondition: String): Int =
        jdbcClient.sql("SELECT count(*) FROM restaurant.$tableAndCondition").query(Int::class.java).single()

    /** The events of this test's saga, in insert order, read back as the consumers would. */
    private fun insertedEvents(): List<Event> =
        KafkaAvroDeserializer().use { deserializer ->
            deserializer.configure(
                mapOf("schema.registry.url" to "mock://restaurant-cdc-outbox", "specific.avro.reader" to true), false,
            )
            jdbcClient.sql("SELECT * FROM restaurant.inserted_event WHERE aggregateid = ? ORDER BY position")
                .param(sagaId.toString())
                .query { row, _ ->
                    val topic = row.getString("aggregatetype")
                    Event(
                        topic = topic,
                        key = row.getString("aggregateid"),
                        type = row.getString("type"),
                        value = deserializer.deserialize(topic, row.getBytes("payload")) as RestaurantApprovalResponseAvroModel,
                    )
                }.list()
        }

    /** 2 x product_2 (50.00) of restaurant_1 (seed data): a total of 100.00. */
    private fun approvalRequest(price: String = "100.00") = RestaurantApprovalRequest(
        id = UUID.randomUUID(),
        sagaId = sagaId,
        restaurantId = RESTAURANT_ID,
        orderId = orderId,
        restaurantOrderStatus = RestaurantOrderStatus.PAID,
        products = listOf(ProductDTO(AVAILABLE_PRODUCT_ID, 2)),
        price = BigDecimal(price),
        createdAt = Clock.System.now(),
    )

    companion object {
        private val RESTAURANT_ID: UUID = UUID.fromString("d215b5f8-0249-4dc5-89a3-51fd148cfb45")
        private val AVAILABLE_PRODUCT_ID: UUID = UUID.fromString("d215b5f8-0249-4dc5-89a3-51fd148cfb48")

        @Container
        @JvmStatic
        val postgres: PostgreSQLContainer = PostgreSQLContainer("postgres:18-alpine")
            .withUrlParam("currentSchema", "restaurant")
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
