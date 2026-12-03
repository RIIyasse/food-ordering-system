package com.ilyasse.foodordering.restaurant.application.outbox.order

import com.ilyasse.foodordering.common.domain.valueobject.OrderApprovalStatus
import com.ilyasse.foodordering.outbox.OutboxStatus
import com.ilyasse.foodordering.restaurant.application.port.output.persistence.OrderOutboxRepository
import com.ilyasse.foodordering.saga.SagaConstants.ORDER_SAGA_NAME
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional
import java.util.UUID
import kotlin.time.Clock
import kotlin.time.toKotlinInstant

/** The order outbox: the approval responses waiting to be sent to order-service. */
@Component
class OrderOutbox(private val orderOutboxRepository: OrderOutboxRepository) {

    private val logger = LoggerFactory.getLogger(javaClass)

    /** The response of the saga [sagaId], if it was already sent. A saga has one approval step, so one response. */
    @Transactional(readOnly = true)
    fun findSentBySagaId(sagaId: UUID): OrderOutboxMessage? =
        orderOutboxRepository.findByTypeAndSagaIdAndOutboxStatus(ORDER_SAGA_NAME, sagaId, OutboxStatus.COMPLETED)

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
        response: RestaurantApprovalResponsePayload,
        approvalStatus: OrderApprovalStatus,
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
                approvalStatus = approvalStatus,
                outboxStatus = outboxStatus,
            )
        )
    }
}
