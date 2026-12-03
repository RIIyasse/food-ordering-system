package com.ilyasse.foodordering.order.application.outbox.payment

import com.ilyasse.foodordering.common.domain.valueobject.OrderStatus
import com.ilyasse.foodordering.order.application.outbox.OutboxPayloadSerializer
import com.ilyasse.foodordering.order.application.port.output.persistence.PaymentOutboxRepository
import com.ilyasse.foodordering.order.domain.exception.OrderDomainException
import com.ilyasse.foodordering.outbox.OutboxStatus
import com.ilyasse.foodordering.saga.SagaConstants.ORDER_SAGA_NAME
import com.ilyasse.foodordering.saga.SagaStatus
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

/** The payment outbox: the payment requests (pay or refund) waiting to be sent to payment-service. */
@Component
class PaymentOutbox(
    private val paymentOutboxRepository: PaymentOutboxRepository,
    private val outboxPayloadSerializer: OutboxPayloadSerializer,
) {

    private val logger = LoggerFactory.getLogger(javaClass)

    @Transactional(readOnly = true)
    fun findByOutboxStatusAndSagaStatus(
        outboxStatus: OutboxStatus, vararg sagaStatus: SagaStatus
    ): List<PaymentOutboxMessage>? {
        return paymentOutboxRepository
            .findByTypeAndOutboxStatusAndSagaStatus(ORDER_SAGA_NAME, outboxStatus, *sagaStatus)
    }

    @Transactional(readOnly = true)
    fun findBySagaIdAndSagaStatus(
        sagaId: UUID,
        vararg sagaStatus: SagaStatus
    ): PaymentOutboxMessage? {
        return paymentOutboxRepository
            .findByTypeAndSagaIdAndSagaStatus(ORDER_SAGA_NAME, sagaId, *sagaStatus)
    }

    /**
     * The oldest rows to send, locked for the relay's transaction (FOR UPDATE SKIP LOCKED): another instance's relay
     * skips them. MANDATORY: without the caller's transaction the locks would end as soon as they are taken.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    fun claim(outboxStatus: OutboxStatus, limit: Int, vararg sagaStatus: SagaStatus): List<PaymentOutboxMessage> =
        paymentOutboxRepository.claim(ORDER_SAGA_NAME, outboxStatus, limit, *sagaStatus)

    @Transactional
    fun save(paymentOutboxMessage: PaymentOutboxMessage) {
        val response = paymentOutboxRepository.save(paymentOutboxMessage)
        if (response == null) {
            logger.info("Could not save PaymentOutboxMessage with outbox id : {}", paymentOutboxMessage.id)
            throw OrderDomainException("Could not save PaymentOutboxMessage with outbox id : ${paymentOutboxMessage.id}")
        }
        logger.info("PaymentOutboxMessage saved with outbox id : {}", paymentOutboxMessage.id)
    }

    @Transactional
    fun delete(outboxStatus: OutboxStatus, vararg sagaStatus: SagaStatus) {
        paymentOutboxRepository.deleteByTypeAndOutboxStatusAndSagaStatus(ORDER_SAGA_NAME, outboxStatus, *sagaStatus)
    }

    /** Adds a new row carrying [request] for the saga [sagaId]. */
    @Transactional
    fun addRequest(
        request: PaymentRequestPayload,
        orderStatus: OrderStatus,
        sagaStatus: SagaStatus,
        outboxStatus: OutboxStatus,
        sagaId: UUID
    ) {
        save(
            PaymentOutboxMessage(
                id = UUID.randomUUID(),
                sagaId = sagaId,
                createdAt = request.createdAt,
                type = ORDER_SAGA_NAME,
                payload = outboxPayloadSerializer.serialize(request),
                sagaStatus = sagaStatus,
                outboxStatus = outboxStatus,
                orderStatus = orderStatus
            )
        )
    }

    /** Puts [request] in an existing row and makes it STARTED again, so the relay sends it. */
    @Transactional
    fun replaceRequest(paymentOutboxMessage: PaymentOutboxMessage, request: PaymentRequestPayload) {
        paymentOutboxMessage.payload = outboxPayloadSerializer.serialize(request)
        paymentOutboxMessage.outboxStatus = OutboxStatus.STARTED
        save(paymentOutboxMessage)
    }
}
