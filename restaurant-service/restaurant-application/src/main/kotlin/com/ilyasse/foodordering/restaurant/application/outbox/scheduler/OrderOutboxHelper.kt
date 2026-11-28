package com.ilyasse.foodordering.restaurant.application.outbox.scheduler

import com.ilyasse.foodordering.common.domain.valueobject.OrderApprovalStatus
import com.ilyasse.foodordering.outbox.OutboxStatus
import com.ilyasse.foodordering.restaurant.application.outbox.model.OrderEventPayload
import com.ilyasse.foodordering.restaurant.application.outbox.model.OrderOutboxMessage
import com.ilyasse.foodordering.restaurant.application.port.output.persistence.OrderOutboxRepository
import com.ilyasse.foodordering.saga.SagaConstants.ORDER_SAGA_NAME
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.util.UUID
import kotlin.time.Clock
import kotlin.time.toKotlinInstant

@Component
class OrderOutboxHelper(private val orderOutboxRepository: OrderOutboxRepository) {

    private val logger = LoggerFactory.getLogger(javaClass)

    @Transactional(readOnly = true)
    fun getCompletedOrderOutboxMessageBySagaIdAndOutboxStatus(sagaId: UUID, outboxStatus: OutboxStatus): OrderOutboxMessage? =
        orderOutboxRepository.findByTypeAndSagaIdAndOutboxStatus(ORDER_SAGA_NAME, sagaId, outboxStatus)

    @Transactional(readOnly = true)
    fun getOrderOutboxMessageByOutboxStatus(outboxStatus: OutboxStatus): List<OrderOutboxMessage> =
        orderOutboxRepository.findByTypeAndOutboxStatus(ORDER_SAGA_NAME, outboxStatus)

    @Transactional
    fun deleteOrderOutboxMessageByOutboxStatus(outboxStatus: OutboxStatus) =
        orderOutboxRepository.deleteByTypeAndOutboxStatus(ORDER_SAGA_NAME, outboxStatus)

    @Transactional
    fun saveOrderOutboxMessage(
        orderEventPayload: OrderEventPayload,
        approvalStatus: OrderApprovalStatus,
        outboxStatus: OutboxStatus,
        sagaId: UUID,
    ) {
        save(
            OrderOutboxMessage(
                id = UUID.randomUUID(),
                sagaId = sagaId,
                createdAt = orderEventPayload.createdAt.toKotlinInstant(),
                processedAt = Clock.System.now(),
                type = ORDER_SAGA_NAME,
                payload = orderEventPayload,
                approvalStatus = approvalStatus,
                outboxStatus = outboxStatus,
            )
        )
    }

    /** Callback of the publisher: records whether the message reached the message bus. */
    @Transactional
    fun updateOutboxStatus(orderOutboxMessage: OrderOutboxMessage, outboxStatus: OutboxStatus) {
        save(orderOutboxMessage.copy(outboxStatus = outboxStatus))
        logger.info("Order outbox table status is updated as: {}", outboxStatus.name)
    }

    private fun save(orderOutboxMessage: OrderOutboxMessage) {
        orderOutboxRepository.save(orderOutboxMessage)
        logger.info("OrderOutboxMessage saved with id: {}", orderOutboxMessage.id)
    }
}
