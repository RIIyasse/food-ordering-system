package com.ilyasse.foodordering.order.application.outbox.restaurantapproval

import com.ilyasse.foodordering.common.domain.valueobject.OrderStatus
import com.ilyasse.foodordering.order.application.outbox.OutboxPayloadSerializer
import com.ilyasse.foodordering.order.application.port.output.persistence.RestaurantApprovalOutboxRepository
import com.ilyasse.foodordering.order.domain.exception.OrderDomainException
import com.ilyasse.foodordering.outbox.OutboxStatus
import com.ilyasse.foodordering.saga.SagaConstants.ORDER_SAGA_NAME
import com.ilyasse.foodordering.saga.SagaStatus
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

/** The restaurant approval outbox: the approval requests waiting to be sent to restaurant-service. */
@Component
class RestaurantApprovalOutbox(
    private val restaurantApprovalOutboxRepository: RestaurantApprovalOutboxRepository,
    private val outboxPayloadSerializer: OutboxPayloadSerializer,
) {

    private val logger = LoggerFactory.getLogger(javaClass)

    @Transactional(readOnly = true)
    fun findByOutboxStatusAndSagaStatus(
        outboxStatus: OutboxStatus, vararg sagaStatus: SagaStatus
    ): List<RestaurantApprovalOutboxMessage>? {
        return restaurantApprovalOutboxRepository
            .findByTypeAndOutboxStatusAndSagaStatus(ORDER_SAGA_NAME, outboxStatus, *sagaStatus)
    }

    @Transactional(readOnly = true)
    fun findBySagaIdAndSagaStatus(
        sagaId: UUID,
        vararg sagaStatus: SagaStatus
    ): RestaurantApprovalOutboxMessage? {
        return restaurantApprovalOutboxRepository
            .findByTypeAndSagaIdAndSagaStatus(ORDER_SAGA_NAME, sagaId, *sagaStatus)
    }

    /**
     * The oldest rows to send, locked for the relay's transaction (FOR UPDATE SKIP LOCKED): another instance's relay
     * skips them. MANDATORY: without the caller's transaction the locks would end as soon as they are taken.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    fun claim(outboxStatus: OutboxStatus, limit: Int, vararg sagaStatus: SagaStatus): List<RestaurantApprovalOutboxMessage> =
        restaurantApprovalOutboxRepository.claim(ORDER_SAGA_NAME, outboxStatus, limit, *sagaStatus)

    @Transactional
    fun save(restaurantApprovalOutboxMessage: RestaurantApprovalOutboxMessage) {
        val response = restaurantApprovalOutboxRepository.save(restaurantApprovalOutboxMessage)
        if (response == null) {
            logger.info("Could not save RestaurantApprovalOutboxMessage with outbox id : {}", restaurantApprovalOutboxMessage.id)
            throw OrderDomainException("Could not save RestaurantApprovalOutboxMessage with outbox id : ${restaurantApprovalOutboxMessage.id}")
        }
        logger.info("RestaurantApprovalOutboxMessage saved with outbox id : {}", restaurantApprovalOutboxMessage.id)
    }

    @Transactional
    fun delete(outboxStatus: OutboxStatus, vararg sagaStatus: SagaStatus) {
        restaurantApprovalOutboxRepository.deleteByTypeAndOutboxStatusAndSagaStatus(ORDER_SAGA_NAME, outboxStatus, *sagaStatus)
    }

    /** Adds a new row carrying [request] for the saga [sagaId]. */
    @Transactional
    fun addRequest(
        request: RestaurantApprovalRequestPayload,
        orderStatus: OrderStatus,
        sagaStatus: SagaStatus,
        outboxStatus: OutboxStatus,
        sagaId: UUID
    ) {
        save(
            RestaurantApprovalOutboxMessage(
                id = UUID.randomUUID(),
                sagaId = sagaId,
                createdAt = request.createdAt,
                type = ORDER_SAGA_NAME,
                payload = outboxPayloadSerializer.serialize(request),
                sagaStatus = sagaStatus,
                orderStatus = orderStatus,
                outboxStatus = outboxStatus
            )
        )
    }
}
