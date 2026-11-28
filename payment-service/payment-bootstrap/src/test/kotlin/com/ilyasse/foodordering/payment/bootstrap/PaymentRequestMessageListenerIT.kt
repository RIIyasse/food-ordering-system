package com.ilyasse.foodordering.payment.bootstrap

import com.ilyasse.foodordering.common.domain.valueobject.PaymentOrderStatus
import com.ilyasse.foodordering.common.domain.valueobject.PaymentStatus
import com.ilyasse.foodordering.outbox.OutboxStatus
import com.ilyasse.foodordering.payment.adapter.persistence.outbox.repository.OrderOutboxJpaRepository
import com.ilyasse.foodordering.payment.application.messaging.paymentrequest.PaymentRequestMessageListener
import com.ilyasse.foodordering.payment.application.messaging.paymentrequest.dto.PaymentRequest
import com.ilyasse.foodordering.saga.SagaConstants.ORDER_SAGA_NAME
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.dao.DataAccessException
import java.math.BigDecimal
import java.sql.SQLException
import java.util.UUID
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import kotlin.time.Clock

/**
 * The same payment request delivered twice must be paid once: the second copy is stopped by the unique index
 * of the outbox table, (type, saga_id, payment_status, outbox_status).
 *
 * Needs the PostgreSQL database of infrastructure/docker-compose/postgresql: run with
 * `./gradlew :payment-service:payment-bootstrap:integrationTest`. Kafka is not needed: the listeners
 * do not start and the outbox scheduler does not run during the test.
 */
@Tag("integration")
@SpringBootTest(
    classes = [PaymentServiceApplication::class],
    properties = [
        "kafka-consumer-config.auto-startup=false",
        "payment-service.outbox-scheduler-initial-delay=3600000",
    ],
)
class PaymentRequestMessageListenerIT {

    private val logger = LoggerFactory.getLogger(javaClass)

    @Autowired
    private lateinit var paymentRequestMessageListener: PaymentRequestMessageListener

    @Autowired
    private lateinit var orderOutboxJpaRepository: OrderOutboxJpaRepository

    @Test
    fun `pays a request delivered twice only once`() {
        val sagaId = UUID.randomUUID()
        paymentRequestMessageListener.completePayment(paymentRequest(sagaId))
        completePaymentExpectingDuplicate(sagaId, "second delivery")

        assertOrderOutbox(sagaId)
    }

    @Test
    fun `pays a request delivered twice at the same time only once`() {
        val sagaId = UUID.randomUUID()
        val executor = Executors.newFixedThreadPool(2)
        try {
            val tasks = (1..2).map { thread ->
                Callable { completePaymentExpectingDuplicate(sagaId, "thread $thread") }
            }
            executor.invokeAll(tasks).forEach { it.get() }
        } finally {
            executor.shutdown()
        }

        assertOrderOutbox(sagaId)
    }

    private fun completePaymentExpectingDuplicate(sagaId: UUID, label: String) {
        try {
            paymentRequestMessageListener.completePayment(paymentRequest(sagaId))
        } catch (e: DataAccessException) {
            logger.error("DataAccessException occurred for {} with sql state: {}", label, (e.rootCause as? SQLException)?.sqlState)
        }
    }

    private fun assertOrderOutbox(sagaId: UUID) {
        val orderOutboxEntity = orderOutboxJpaRepository.findByTypeAndSagaIdAndPaymentStatusAndOutboxStatus(
            ORDER_SAGA_NAME, sagaId, PaymentStatus.COMPLETED, OutboxStatus.STARTED,
        )
        assertThat(orderOutboxEntity).isNotNull
        assertThat(orderOutboxEntity!!.sagaId).isEqualTo(sagaId)
    }

    private fun paymentRequest(sagaId: UUID) = PaymentRequest(
        id = UUID.randomUUID(),
        sagaId = sagaId,
        orderId = UUID.randomUUID(),
        customerId = CUSTOMER_ID,
        price = PRICE,
        createdAt = Clock.System.now(),
        paymentOrderStatus = PaymentOrderStatus.PENDING,
    )

    private companion object {
        // Customer with a credit entry of 500.00 in init-data.sql.
        val CUSTOMER_ID: UUID = UUID.fromString("d215b5f8-0249-4dc5-89a3-51fd148cfb41")
        val PRICE = BigDecimal("100")
    }
}
