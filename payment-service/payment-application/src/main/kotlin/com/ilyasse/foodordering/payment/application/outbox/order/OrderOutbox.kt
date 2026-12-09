package com.ilyasse.foodordering.payment.application.outbox.order

import com.ilyasse.foodordering.common.domain.valueobject.PaymentStatus
import com.ilyasse.foodordering.outbox.OutboxStatus
import com.ilyasse.foodordering.payment.application.port.output.messaging.order.PaymentResponsePublisher
import com.ilyasse.foodordering.payment.application.port.output.persistence.OrderOutboxRepository
import com.ilyasse.foodordering.payment.application.port.output.persistence.OrderSagaRepository
import com.ilyasse.foodordering.saga.SagaConstants.ORDER_SAGA_NAME
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional
import java.util.UUID
import kotlin.time.Clock
import kotlin.time.toKotlinInstant

/**
 * The order outbox: the payment responses waiting for the relay to send them to order-service. With
 * `outbox.publisher: cdc` or `cdc-drain`, [OrderSagaOutbox] takes its place in the use case; the relay still reads the
 * rows from here until none is left (ADR-0004).
 */
@Component
class OrderOutbox(
    private val orderOutboxRepository: OrderOutboxRepository,
    private val orderSagaRepository: OrderSagaRepository,
    private val paymentResponsePublisher: PaymentResponsePublisher,
) : PaymentResponseOutbox {

    private val logger = LoggerFactory.getLogger(javaClass)

    /**
     * A response sent by the relay, or given by an instance that writes to order_saga: while the flag changes, both
     * kinds of instance run, and a request delivered again can reach either one.
     */
    @Transactional(readOnly = true)
    override fun findResponse(sagaId: UUID, paymentStatus: PaymentStatus): PaymentResponsePayload? =
        orderSagaRepository.findByTypeAndSagaIdAndPaymentStatus(ORDER_SAGA_NAME, sagaId, paymentStatus)?.response
            ?: orderOutboxRepository.findByTypeAndSagaIdAndPaymentStatusAndOutboxStatus(
                ORDER_SAGA_NAME, sagaId, paymentStatus, OutboxStatus.COMPLETED,
            )?.payload

    /** Adds a STARTED row carrying [response], for the relay. */
    @Transactional
    override fun add(sagaId: UUID, response: PaymentResponsePayload) =
        addResponse(response, response.paymentStatus, OutboxStatus.STARTED, sagaId)

    /** Sends [response] straight to Kafka. It was given once already: a failure of this send is only logged. */
    override fun resend(sagaId: UUID, response: PaymentResponsePayload) {
        paymentResponsePublisher.publish(
            OrderOutboxMessage(
                id = UUID.randomUUID(),
                sagaId = sagaId,
                createdAt = response.createdAt.toKotlinInstant(),
                processedAt = null,
                type = ORDER_SAGA_NAME,
                payload = response,
                paymentStatus = response.paymentStatus,
                outboxStatus = OutboxStatus.COMPLETED,
            )
        )
    }

    /** The oldest row with [paymentStatus] of the saga [sagaId], whatever its outbox status. */
    @Transactional(readOnly = true)
    fun findBySagaIdAndPaymentStatus(sagaId: UUID, paymentStatus: PaymentStatus): OrderOutboxMessage? =
        orderOutboxRepository.findFirstByTypeAndSagaIdAndPaymentStatus(ORDER_SAGA_NAME, sagaId, paymentStatus)

    @Transactional(readOnly = true)
    fun findByOutboxStatus(outboxStatus: OutboxStatus): List<OrderOutboxMessage> =
        orderOutboxRepository.findByTypeAndOutboxStatus(ORDER_SAGA_NAME, outboxStatus)

    /**
     * The oldest rows to send, locked for the relay's transaction (FOR UPDATE SKIP LOCKED): another instance's relay
     * skips them. MANDATORY: without the caller's transaction the locks would end as soon as they are taken.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    fun claim(outboxStatus: OutboxStatus, limit: Int): List<OrderOutboxMessage> =
        orderOutboxRepository.claim(ORDER_SAGA_NAME, outboxStatus, limit)

    @Transactional
    fun save(orderOutboxMessage: OrderOutboxMessage) {
        orderOutboxRepository.save(orderOutboxMessage)
        logger.info("OrderOutboxMessage saved with outbox id: {}", orderOutboxMessage.id)
    }

    @Transactional
    fun delete(outboxStatus: OutboxStatus) =
        orderOutboxRepository.deleteByTypeAndOutboxStatus(ORDER_SAGA_NAME, outboxStatus)

    /** Adds a new row carrying [response] for the saga [sagaId]. */
    @Transactional
    fun addResponse(
        response: PaymentResponsePayload,
        paymentStatus: PaymentStatus,
        outboxStatus: OutboxStatus,
        sagaId: UUID,
    ) {
        save(
            OrderOutboxMessage(
                id = UUID.randomUUID(),
                sagaId = sagaId,
                createdAt = response.createdAt.toKotlinInstant(),
                processedAt = Clock.System.now(),
                type = ORDER_SAGA_NAME,
                payload = response,
                paymentStatus = paymentStatus,
                outboxStatus = outboxStatus,
            )
        )
    }
}
