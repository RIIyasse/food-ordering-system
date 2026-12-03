package com.ilyasse.foodordering.order.bootstrap

import com.ilyasse.foodordering.common.test.NoKafka
import com.ilyasse.foodordering.common.domain.valueobject.CustomerId
import com.ilyasse.foodordering.common.domain.valueobject.Money
import com.ilyasse.foodordering.common.domain.valueobject.OrderApprovalStatus
import com.ilyasse.foodordering.common.domain.valueobject.OrderStatus
import com.ilyasse.foodordering.common.domain.valueobject.PaymentStatus
import com.ilyasse.foodordering.common.domain.valueobject.RestaurantId
import com.ilyasse.foodordering.order.application.outbox.payment.PaymentOutbox
import com.ilyasse.foodordering.order.application.outbox.payment.PaymentOutboxRelay
import com.ilyasse.foodordering.order.application.outbox.payment.PaymentRequestPayload
import com.ilyasse.foodordering.order.application.outbox.restaurantapproval.RestaurantApprovalOutbox
import com.ilyasse.foodordering.order.application.outbox.restaurantapproval.RestaurantApprovalRequestPayload
import com.ilyasse.foodordering.order.application.port.output.persistence.OrderRepository
import com.ilyasse.foodordering.order.application.saga.payment.HandlePaymentResponseUseCase
import com.ilyasse.foodordering.order.application.saga.payment.dto.PaymentResponse
import com.ilyasse.foodordering.order.application.saga.restaurantapproval.HandleRestaurantApprovalResponseUseCase
import com.ilyasse.foodordering.order.application.saga.restaurantapproval.dto.RestaurantApprovalResponse
import com.ilyasse.foodordering.order.domain.entity.Order
import com.ilyasse.foodordering.order.domain.entity.OrderItem
import com.ilyasse.foodordering.order.domain.valueobject.Product
import com.ilyasse.foodordering.order.domain.valueobject.ProductId
import com.ilyasse.foodordering.outbox.OutboxStatus
import com.ilyasse.foodordering.saga.SagaStatus
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.assertj.core.api.Assertions.catchThrowable
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.whenever
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.dao.DataAccessException
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.dao.OptimisticLockingFailureException
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean
import org.testcontainers.junit.jupiter.Container
import org.testcontainers.junit.jupiter.Testcontainers
import org.testcontainers.postgresql.PostgreSQLContainer
import java.sql.SQLException
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.util.UUID
import java.util.concurrent.CyclicBarrier
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit.SECONDS
import kotlin.time.Clock

/**
 * The two guards of the outbox rows against concurrent writers, on a real PostgreSQL:
 * - the `@Version` column, which rejects an update made from a stale copy of a row (OptimisticLockingFailureException);
 * - the unique index on (type, saga_id, saga_status), which rejects a second row for the same saga step
 *   (DataIntegrityViolationException).
 *
 * The saga steps skip a response delivered twice in a row (see OrderSagaTest). These tests cover the case the
 * in-memory fakes cannot: two copies of a response handled at the same time, both past that check before either
 * one commits. The Kafka listeners skip both failures (see logDuplicateOrRethrow), recognising the unique
 * violation by its SQL state, 23505.
 *
 * Kafka is not involved: the listeners do not start and the outbox relays do not run, the tests call the use cases.
 */
@SpringBootTest(
    properties = [
        NoKafka.BOOTSTRAP_SERVERS,
        NoKafka.SCHEMA_REGISTRY_URL,
        "kafka-consumer-config.auto-startup=false",
        "order-service.outbox-scheduler-initial-delay=3600000",
        "spring.ai.openai.api-key=not-used",
        "spring.jpa.show-sql=false",
        // The order migrations, plus an empty stand-in for the restaurant view that Hibernate validates.
        "spring.flyway.locations=classpath:db/migration,classpath:db/test-stubs",
    ]
)
@Testcontainers(disabledWithoutDocker = true)
class OrderSagaConcurrencyTest {

    @Autowired
    private lateinit var paymentResponseUseCase: HandlePaymentResponseUseCase

    @Autowired
    private lateinit var approvalResponseUseCase: HandleRestaurantApprovalResponseUseCase

    @Autowired
    private lateinit var paymentOutbox: PaymentOutbox

    @Autowired
    private lateinit var restaurantApprovalOutbox: RestaurantApprovalOutbox

    @Autowired
    private lateinit var paymentOutboxRelay: PaymentOutboxRelay

    @Autowired
    private lateinit var jdbcClient: JdbcClient

    // A spy, so the race tests can hold both transactions right after their "already processed?" check.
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

    @BeforeEach
    fun createOrder() {
        // What CreateOrderTransaction saves: the PENDING order and its payment request.
        orderRepository.save(order)
        paymentOutbox.addRequest(
            PaymentRequestPayload(
                orderId = order.id.value.toString(),
                customerId = order.customerId.value.toString(),
                price = order.price.amount,
                createdAt = ZonedDateTime.now(ZoneOffset.UTC),
                paymentOrderStatus = "PENDING",
            ),
            OrderStatus.PENDING, SagaStatus.STARTED, OutboxStatus.STARTED, sagaId,
        )
    }

    @Test
    fun `the version rejects an outbox row saved from a stale copy`() {
        // The relay read the row and sent the payment request; payment-service answered before Kafka's callback ran.
        val staleRow = paymentOutbox.findBySagaIdAndSagaStatus(sagaId, SagaStatus.STARTED)!!
        paymentResponseUseCase.paymentCompleted(paymentResponse())

        assertThatThrownBy { paymentOutboxRelay.updateOutboxStatus(staleRow, OutboxStatus.COMPLETED) }
            .isInstanceOf(OptimisticLockingFailureException::class.java)

        // The saga's update is kept: the stale copy did not put the row back in STARTED.
        assertThat(paymentSagaStatuses()).containsExactly(SagaStatus.PROCESSING)
    }

    @Test
    fun `the unique index rejects a second approval row for the same saga`() {
        // The approval row a concurrent copy of the response has just committed.
        restaurantApprovalOutbox.addRequest(
            approvalRequest(), OrderStatus.PAID, SagaStatus.PROCESSING, OutboxStatus.STARTED, sagaId,
        )

        val failure = catchThrowable { paymentResponseUseCase.paymentCompleted(paymentResponse()) }

        assertThat(failure).isInstanceOf(DataIntegrityViolationException::class.java)
        assertThat(sqlState(failure)).isEqualTo(UNIQUE_VIOLATION_SQL_STATE)

        // The whole transaction is rolled back.
        assertThat(orderStatus()).isEqualTo(OrderStatus.PENDING)
        assertThat(paymentSagaStatuses()).containsExactly(SagaStatus.STARTED)
    }

    @Test
    fun `a payment response handled twice at the same time pays the order once`() {
        holdBothTransactionsAfterTheirCheck()

        val failures = handleTwiceConcurrently { paymentResponseUseCase.paymentCompleted(paymentResponse()) }

        // Hibernate flushes inserts before updates: the loser fails on the approval row's unique index
        // before it reaches the version of the payment row.
        assertThat(failures).hasSize(1)
        assertThat(failures.single()).isInstanceOf(DataIntegrityViolationException::class.java)
        assertThat(sqlState(failures.single())).isEqualTo(UNIQUE_VIOLATION_SQL_STATE)
        assertThat(orderStatus()).isEqualTo(OrderStatus.PAID)
        assertThat(paymentSagaStatuses()).containsExactly(SagaStatus.PROCESSING)
        assertThat(approvalSagaStatuses()).containsExactly(SagaStatus.PROCESSING)
    }

    @Test
    fun `an approval response handled twice at the same time approves the order once`() {
        paymentResponseUseCase.paymentCompleted(paymentResponse())
        holdBothTransactionsAfterTheirCheck()

        val failures = handleTwiceConcurrently { approvalResponseUseCase.orderApproved(approvalResponse()) }

        // Approving only updates rows: the loser fails on the version of the approval row.
        assertThat(failures).hasSize(1)
        assertThat(failures.single()).isInstanceOf(OptimisticLockingFailureException::class.java)
        assertThat(orderStatus()).isEqualTo(OrderStatus.APPROVED)
        assertThat(paymentSagaStatuses()).containsExactly(SagaStatus.SUCCEEDED)
        assertThat(approvalSagaStatuses()).containsExactly(SagaStatus.SUCCEEDED)
    }

    /**
     * The saga steps load the order right after finding the outbox row they expect. Making both transactions wait
     * for each other there means both have seen the row in its old status before either one writes.
     */
    private fun holdBothTransactionsAfterTheirCheck() {
        val barrier = CyclicBarrier(2)
        doAnswer { invocation ->
            barrier.await(10, SECONDS)
            invocation.callRealMethod()
        }.whenever(orderRepository).findById(order.id)
    }

    /** Runs [handle] on two threads at once and returns what the failing calls threw. */
    private fun handleTwiceConcurrently(handle: () -> Unit): List<Throwable> {
        val executor = Executors.newFixedThreadPool(2)
        try {
            return List(2) { executor.submit<Throwable?> { runCatching(handle).exceptionOrNull() } }
                .mapNotNull { it.get(30, SECONDS) }
        } finally {
            executor.shutdownNow()
        }
    }

    /** What the listeners look at to tell a duplicate from any other constraint violation. */
    private fun sqlState(failure: Throwable): String? =
        ((failure as DataAccessException).rootCause as? SQLException)?.sqlState

    private fun orderStatus(): OrderStatus =
        jdbcClient.sql("""SELECT order_status FROM "order".orders WHERE id = ?""")
            .param(order.id.value)
            .query { row, _ -> OrderStatus.valueOf(row.getString("order_status")) }
            .single()

    private fun paymentSagaStatuses(): List<SagaStatus> = sagaStatuses("payment_outbox")

    private fun approvalSagaStatuses(): List<SagaStatus> = sagaStatuses("restaurant_approval_outbox")

    private fun sagaStatuses(table: String): List<SagaStatus> =
        jdbcClient.sql("""SELECT saga_status FROM "order".$table WHERE saga_id = ?""")
            .param(sagaId)
            .query { row, _ -> SagaStatus.valueOf(row.getString("saga_status")) }
            .list()

    private fun paymentResponse() = PaymentResponse(
        id = UUID.randomUUID().toString(),
        sagaId = sagaId.toString(),
        orderId = order.id.value.toString(),
        paymentId = UUID.randomUUID().toString(),
        customerId = order.customerId.value.toString(),
        price = order.price.amount,
        createdAt = Clock.System.now(),
        paymentStatus = PaymentStatus.COMPLETED,
        failureMessages = mutableListOf(),
    )

    private fun approvalResponse() = RestaurantApprovalResponse(
        id = UUID.randomUUID().toString(),
        sagaId = sagaId.toString(),
        orderId = order.id.value.toString(),
        restaurantId = order.restaurantId.value.toString(),
        createdAt = Clock.System.now(),
        orderApprovalStatus = OrderApprovalStatus.APPROVED,
        failureMessages = mutableListOf(),
    )

    private fun approvalRequest() = RestaurantApprovalRequestPayload(
        orderId = order.id.value.toString(),
        restaurantId = order.restaurantId.value.toString(),
        price = order.price.amount,
        createdAt = ZonedDateTime.now(ZoneOffset.UTC),
        restaurantOrderStatus = "PAID",
        products = emptyList(),
    )

    companion object {
        private const val UNIQUE_VIOLATION_SQL_STATE = "23505"

        @Container
        @JvmStatic
        val postgres: PostgreSQLContainer = PostgreSQLContainer("postgres:18-alpine")
            // Same connection settings as application.yml: the order schema, and the enum columns bound as text.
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
