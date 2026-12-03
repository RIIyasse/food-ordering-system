package com.ilyasse.foodordering.payment.bootstrap

import com.ilyasse.foodordering.common.domain.valueobject.PaymentOrderStatus
import com.ilyasse.foodordering.common.domain.valueobject.PaymentStatus
import com.ilyasse.foodordering.common.test.NoKafka
import com.ilyasse.foodordering.common.test.TwoRelays
import com.ilyasse.foodordering.outbox.OutboxRelayProperties
import com.ilyasse.foodordering.outbox.OutboxStatus
import com.ilyasse.foodordering.payment.application.exception.PaymentApplicationServiceException
import com.ilyasse.foodordering.payment.application.outbox.order.OrderOutbox
import com.ilyasse.foodordering.payment.application.outbox.order.OrderOutboxMessage
import com.ilyasse.foodordering.payment.application.outbox.order.OrderOutboxRelay
import com.ilyasse.foodordering.payment.application.outbox.order.PaymentResponsePayload
import com.ilyasse.foodordering.payment.application.port.output.messaging.order.PaymentResponsePublisher
import com.ilyasse.foodordering.payment.application.port.output.persistence.CreditEntryRepository
import com.ilyasse.foodordering.payment.application.port.output.persistence.OrderOutboxRepository
import com.ilyasse.foodordering.payment.application.usecase.paymentrequest.HandlePaymentRequestUseCase
import com.ilyasse.foodordering.payment.application.usecase.paymentrequest.dto.PaymentRequest
import com.ilyasse.foodordering.payment.domain.exception.PaymentNotFoundException
import com.ilyasse.foodordering.saga.SagaConstants.ORDER_SAGA_NAME
import java.math.BigDecimal
import java.sql.SQLException
import java.util.UUID
import java.util.concurrent.CyclicBarrier
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit.SECONDS
import kotlin.time.Clock
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.assertj.core.api.Assertions.catchThrowable
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.never
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.dao.DataAccessException
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean
import org.testcontainers.junit.jupiter.Container
import org.testcontainers.junit.jupiter.Testcontainers
import org.testcontainers.postgresql.PostgreSQLContainer

/**
 * The payment requests on a real PostgreSQL: a request must move the customer's credit at most once, however often
 * Kafka delivers it, and the credit must always match the credit history.
 *
 * The guard against duplicates is the unique index of the outbox table, (type, saga_id, payment_status,
 * outbox_status): a second copy of a request fails on it with a unique violation (SQL state 23505), which the Kafka
 * listener logs and skips (see logDuplicateOrRethrow), and its whole transaction is rolled back.
 *
 * Kafka is not involved: the listeners do not start, the outbox relay does not run, the tests call the use case and
 * the response publisher is a mock.
 */
@SpringBootTest(
    properties = [
        NoKafka.BOOTSTRAP_SERVERS,
        NoKafka.SCHEMA_REGISTRY_URL,
        "kafka-consumer-config.auto-startup=false",
        "payment-service.outbox-scheduler-initial-delay=3600000",
        "spring.jpa.show-sql=false",
    ]
)
@Testcontainers(disabledWithoutDocker = true)
@DisplayName("Payment requests")
class PaymentRequestConcurrencyIT {

    @Autowired
    private lateinit var handlePaymentRequestUseCase: HandlePaymentRequestUseCase

    @Autowired
    private lateinit var orderOutboxRepository: OrderOutboxRepository

    @Autowired
    private lateinit var orderOutboxRelay: OrderOutboxRelay

    @Autowired
    private lateinit var orderOutbox: OrderOutbox

    @Autowired
    private lateinit var outboxRelayProperties: OutboxRelayProperties

    @Autowired
    private lateinit var jdbcClient: JdbcClient

    // A spy, so the race tests can hold both transactions right after their "already answered?" check.
    @MockitoSpyBean
    private lateinit var creditEntryRepository: CreditEntryRepository

    // Stands in for the Kafka publisher, so the tests can see the responses sent again.
    @MockitoBean
    private lateinit var paymentResponsePublisher: PaymentResponsePublisher

    // A new customer for each test, so the tests do not share a credit.
    private val customerId = UUID.randomUUID()
    private val sagaId = UUID.randomUUID()
    private val orderId = UUID.randomUUID()

    @BeforeEach
    fun createCustomer() {
        addCustomer(customerId, INITIAL_CREDIT)
    }

    @Nested
    @DisplayName("Paying an order")
    inner class CompletePayment {

        @Test
        fun `takes the price from the customer's credit`() {
            handlePaymentRequestUseCase.completePayment(paymentRequest())

            assertPaidOnce()
        }

        @Test
        fun `fails and leaves the credit as it was when the credit does not cover the price`() {
            val poorCustomerId = UUID.randomUUID()
            addCustomer(poorCustomerId, BigDecimal("50.00"))

            handlePaymentRequestUseCase.completePayment(paymentRequest().copy(customerId = poorCustomerId))

            assertThat(paymentStatuses()).containsExactly(PaymentStatus.FAILED)
            assertThat(credit(poorCustomerId)).isEqualByComparingTo("50.00")
            assertThat(creditHistoryBalance(poorCustomerId)).isEqualByComparingTo("50.00")
            assertThat(outboxRows()).containsExactly(PaymentStatus.FAILED to OutboxStatus.STARTED)
            val response = orderOutboxRepository.findByTypeAndSagaIdAndPaymentStatusAndOutboxStatus(
                ORDER_SAGA_NAME, sagaId, PaymentStatus.FAILED, OutboxStatus.STARTED,
            )!!
            assertThat(response.payload.failureMessages).anyMatch { it.contains("doesn't have enough credit") }
        }

        @Test
        fun `is rejected and changes nothing for a customer without credit`() {
            val request = paymentRequest().copy(customerId = UUID.randomUUID())

            assertThatThrownBy { handlePaymentRequestUseCase.completePayment(request) }
                .isInstanceOf(PaymentApplicationServiceException::class.java)

            assertThat(paymentStatuses()).isEmpty()
            assertThat(outboxRows()).isEmpty()
            verify(paymentResponsePublisher, never()).publish(any())
        }
    }

    @Nested
    @DisplayName("Cancelling a payment")
    inner class CancelPayment {

        @Test
        fun `refunds the paid order`() {
            handlePaymentRequestUseCase.completePayment(paymentRequest())

            handlePaymentRequestUseCase.cancelPayment(paymentRequest(PaymentOrderStatus.CANCELLED))

            assertThat(paymentStatuses()).containsExactly(PaymentStatus.CANCELLED)
            assertThat(credit()).isEqualByComparingTo(INITIAL_CREDIT)
            assertThat(credit()).isEqualByComparingTo(creditHistoryBalance())
            assertThat(outboxRows()).containsExactlyInAnyOrder(
                PaymentStatus.COMPLETED to OutboxStatus.STARTED,
                PaymentStatus.CANCELLED to OutboxStatus.STARTED,
            )
        }

        @Test
        fun `is rejected and changes nothing for an order never paid`() {
            assertThatThrownBy { handlePaymentRequestUseCase.cancelPayment(paymentRequest(PaymentOrderStatus.CANCELLED)) }
                .isInstanceOf(PaymentNotFoundException::class.java)

            assertThat(paymentStatuses()).isEmpty()
            assertThat(credit()).isEqualByComparingTo(INITIAL_CREDIT)
            assertThat(outboxRows()).isEmpty()
        }
    }

    /** Kafka delivers at least once: the same request may come again, even while the first copy is running. */
    @Nested
    @DisplayName("A request delivered twice")
    inner class DuplicateDelivery {

        @Test
        fun `pays the order once`() {
            handlePaymentRequestUseCase.completePayment(paymentRequest())

            // The response is still in the outbox (STARTED): the second copy fails on the unique index.
            val failure = catchThrowable { handlePaymentRequestUseCase.completePayment(paymentRequest()) }

            assertIsDuplicate(failure)
            assertPaidOnce()
        }

        @Test
        fun `pays the order once when both copies run at the same time`() {
            holdBothTransactionsAfterTheirCheck()

            val failures = handleTwiceConcurrently { handlePaymentRequestUseCase.completePayment(paymentRequest()) }

            assertThat(failures).hasSize(1)
            assertIsDuplicate(failures.single())
            assertPaidOnce()
        }

        @Test
        fun `resends the response without paying again once the response was sent`() {
            handlePaymentRequestUseCase.completePayment(paymentRequest())
            markResponseSent(PaymentStatus.COMPLETED)

            handlePaymentRequestUseCase.completePayment(paymentRequest())

            // The response already sent goes out again: order-service may have missed it.
            val resent = argumentCaptor<OrderOutboxMessage>()
            verify(paymentResponsePublisher, times(1)).publish(resent.capture())
            assertThat(resent.firstValue.sagaId).isEqualTo(sagaId)
            assertThat(resent.firstValue.payload.orderId).isEqualTo(orderId)
            assertThat(resent.firstValue.paymentStatus).isEqualTo(PaymentStatus.COMPLETED)

            assertThat(paymentStatuses()).containsExactly(PaymentStatus.COMPLETED)
            assertThat(credit()).isEqualByComparingTo(INITIAL_CREDIT - PRICE)
            assertThat(credit()).isEqualByComparingTo(creditHistoryBalance())
            assertThat(outboxRows()).containsExactly(PaymentStatus.COMPLETED to OutboxStatus.COMPLETED)
        }

        @Test
        fun `refunds the order once when two cancel copies run at the same time`() {
            handlePaymentRequestUseCase.completePayment(paymentRequest())
            holdBothTransactionsAfterTheirCheck()

            val failures = handleTwiceConcurrently {
                handlePaymentRequestUseCase.cancelPayment(paymentRequest(PaymentOrderStatus.CANCELLED))
            }

            assertThat(failures).hasSize(1)
            assertIsDuplicate(failures.single())
            assertThat(paymentStatuses()).containsExactly(PaymentStatus.CANCELLED)
            assertThat(credit()).isEqualByComparingTo(INITIAL_CREDIT)
            assertThat(credit()).isEqualByComparingTo(creditHistoryBalance())
            assertThat(outboxRows()).containsExactlyInAnyOrder(
                PaymentStatus.COMPLETED to OutboxStatus.STARTED,
                PaymentStatus.CANCELLED to OutboxStatus.STARTED,
            )
        }
    }

    @Nested
    @DisplayName("Concurrent payments of one customer")
    inner class ConcurrentPayments {

        // Both transactions are released together right before reading the credit. Without the row lock taken by
        // findByCustomerId, both read 500.00 and the second write overwrites the first (lost update: 400.00 left
        // while the history says 300.00). With it, the second one waits for the first to commit and reads 400.00.
        @Test
        fun `take both prices from the credit`() {
            holdBothTransactionsAfterTheirCheck()
            val requests = listOf(
                paymentRequest(),
                paymentRequest().copy(sagaId = UUID.randomUUID(), orderId = UUID.randomUUID()),
            )

            val failures = handleConcurrently(requests.map { { handlePaymentRequestUseCase.completePayment(it) } })

            assertThat(failures).isEmpty()
            assertThat(credit()).isEqualByComparingTo(INITIAL_CREDIT - PRICE * BigDecimal(2))
            assertThat(credit()).isEqualByComparingTo(creditHistoryBalance())
            assertThat(debits()).isEqualTo(2)
        }
    }

    // helpers

    /**
     * The use case reads the customer's credit right after checking whether the request was already answered.
     * Making both transactions wait for each other there means both have passed that check before either one writes.
     */
    private fun holdBothTransactionsAfterTheirCheck() {
        val barrier = CyclicBarrier(2)
        doAnswer { invocation ->
            barrier.await(10, SECONDS)
            invocation.callRealMethod()
        }.whenever(creditEntryRepository).findByCustomerId(any())
    }

    /** Runs [handle] on two threads at once and returns what the failing calls threw. */
    private fun handleTwiceConcurrently(handle: () -> Unit): List<Throwable> = handleConcurrently(listOf(handle, handle))

    private fun handleConcurrently(handles: List<() -> Unit>): List<Throwable> {
        val executor = Executors.newFixedThreadPool(handles.size)
        try {
            return handles.map { handle -> executor.submit<Throwable?> { runCatching(handle).exceptionOrNull() } }
                .mapNotNull { it.get(30, SECONDS) }
        } finally {
            executor.shutdownNow()
        }
    }

    /** What the relay does once Kafka acknowledged the response. */
    private fun markResponseSent(paymentStatus: PaymentStatus) {
        val row = orderOutboxRepository.findByTypeAndSagaIdAndPaymentStatusAndOutboxStatus(
            ORDER_SAGA_NAME, sagaId, paymentStatus, OutboxStatus.STARTED,
        )!!
        orderOutboxRelay.updateOutboxStatus(row, OutboxStatus.COMPLETED)
    }

    /** The failure the Kafka listener recognises as a duplicate and skips. */
    private fun assertIsDuplicate(failure: Throwable?) {
        assertThat(failure).isInstanceOf(DataIntegrityViolationException::class.java)
        assertThat(((failure as DataAccessException).rootCause as? SQLException)?.sqlState)
            .isEqualTo(UNIQUE_VIOLATION_SQL_STATE)
    }

    private fun assertPaidOnce() {
        assertThat(paymentStatuses()).containsExactly(PaymentStatus.COMPLETED)
        assertThat(credit()).isEqualByComparingTo(INITIAL_CREDIT - PRICE)
        assertThat(credit()).isEqualByComparingTo(creditHistoryBalance())
        assertThat(debits()).isEqualTo(1)
        assertThat(outboxRows()).containsExactly(PaymentStatus.COMPLETED to OutboxStatus.STARTED)
    }

    private fun addCustomer(customerId: UUID, credit: BigDecimal) {
        jdbcClient.sql("INSERT INTO payment.credit_entry(id, customer_id, total_credit_amount) VALUES (?, ?, ?)")
            .params(UUID.randomUUID(), customerId, credit)
            .update()
        jdbcClient.sql("INSERT INTO payment.credit_history(id, customer_id, amount, type) VALUES (?, ?, ?, 'CREDIT')")
            .params(UUID.randomUUID(), customerId, credit)
            .update()
    }

    private fun credit(customerId: UUID = this.customerId): BigDecimal =
        jdbcClient.sql("SELECT total_credit_amount FROM payment.credit_entry WHERE customer_id = ?")
            .param(customerId)
            .query(BigDecimal::class.java)
            .single()

    /** The credit according to the history: credits minus debits. */
    private fun creditHistoryBalance(customerId: UUID = this.customerId): BigDecimal =
        jdbcClient.sql(
            """SELECT COALESCE(SUM(CASE WHEN type = 'CREDIT' THEN amount ELSE -amount END), 0)
               FROM payment.credit_history WHERE customer_id = ?"""
        )
            .param(customerId)
            .query(BigDecimal::class.java)
            .single()

    private fun debits(): Int =
        jdbcClient.sql("SELECT COUNT(*) FROM payment.credit_history WHERE customer_id = ? AND type = 'DEBIT'")
            .param(customerId)
            .query(Int::class.java)
            .single()

    private fun paymentStatuses(): List<PaymentStatus> =
        jdbcClient.sql("SELECT status FROM payment.payments WHERE order_id = ?")
            .param(orderId)
            .query { row, _ -> PaymentStatus.valueOf(row.getString("status")) }
            .list()

    private fun outboxRows(): List<Pair<PaymentStatus, OutboxStatus>> =
        jdbcClient.sql("SELECT payment_status, outbox_status FROM payment.order_outbox WHERE saga_id = ?")
            .param(sagaId)
            .query { row, _ ->
                PaymentStatus.valueOf(row.getString("payment_status")) to
                    OutboxStatus.valueOf(row.getString("outbox_status"))
            }
            .list()

    private fun paymentRequest(status: PaymentOrderStatus = PaymentOrderStatus.PENDING) = PaymentRequest(
        id = UUID.randomUUID(),
        sagaId = sagaId,
        orderId = orderId,
        customerId = customerId,
        price = PRICE,
        createdAt = Clock.System.now(),
        paymentOrderStatus = status,
    )

    @Nested
    @DisplayName("Two instances' outbox relays")
    inner class TwoInstances {

        /**
         * Two instances run the relay at the same time on its waiting rows, twice a batch: each relay takes a
         * batch of its own, and every row is sent once and marked COMPLETED (see TwoRelays).
         */
        @Test
        fun `send each response once`() {
            // The rows the other tests left waiting would take part of the batches.
            jdbcClient.sql("DELETE FROM payment.order_outbox WHERE outbox_status = 'STARTED'").update()
            val sagaIds = List(2 * outboxRelayProperties.batchSize) { UUID.randomUUID().also(::addWaitingResponse) }
            val twoRelays = TwoRelays()
            whenever(paymentResponsePublisher.publish(any())).thenAnswer {
                twoRelays.publish((it.arguments[0] as OrderOutboxMessage).sagaId)
            }

            twoRelays.run { orderOutboxRelay.processOutboxMessage() }

            assertThat(twoRelays.sentIds()).containsExactlyInAnyOrderElementsOf(sagaIds)
            assertThat(twoRelays.sentPerRelay()).containsExactly(outboxRelayProperties.batchSize, outboxRelayProperties.batchSize)
            assertThat(outboxStatuses(sagaIds)).hasSize(sagaIds.size).containsOnly(OutboxStatus.COMPLETED)
        }

        private fun addWaitingResponse(sagaId: UUID) = orderOutbox.addResponse(
            PaymentResponsePayload(
                paymentId = UUID.randomUUID(),
                customerId = customerId,
                orderId = UUID.randomUUID(),
                price = PRICE,
                createdAt = java.time.Instant.now(),
                paymentStatus = PaymentStatus.COMPLETED,
            ),
            PaymentStatus.COMPLETED, OutboxStatus.STARTED, sagaId,
        )

        private fun outboxStatuses(sagaIds: List<UUID>): List<OutboxStatus> =
            jdbcClient.sql("SELECT saga_id, outbox_status FROM payment.order_outbox")
                .query { row, _ -> row.getObject("saga_id", UUID::class.java) to OutboxStatus.valueOf(row.getString("outbox_status")) }
                .list()
                .filter { it.first in sagaIds }
                .map { it.second }
    }

    companion object {
        private const val UNIQUE_VIOLATION_SQL_STATE = "23505"
        private val INITIAL_CREDIT = BigDecimal("500.00")
        private val PRICE = BigDecimal("100.00")

        @Container
        @JvmStatic
        val postgres: PostgreSQLContainer = PostgreSQLContainer("postgres:18-alpine")
            // Same connection settings as application.yml: the payment schema, and the enum columns bound as text.
            .withUrlParam("currentSchema", "payment")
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
