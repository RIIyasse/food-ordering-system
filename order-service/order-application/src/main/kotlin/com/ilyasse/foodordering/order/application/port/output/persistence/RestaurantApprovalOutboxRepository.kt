package com.ilyasse.foodordering.order.application.port.output.persistence

import com.ilyasse.foodordering.order.application.outbox.restaurantapproval.RestaurantApprovalOutboxMessage
import com.ilyasse.foodordering.outbox.OutboxStatus
import com.ilyasse.foodordering.saga.SagaStatus
import java.util.UUID

interface RestaurantApprovalOutboxRepository {

    fun save(restaurantApprovalOutboxMessage: RestaurantApprovalOutboxMessage): RestaurantApprovalOutboxMessage

    fun findByTypeAndOutboxStatusAndSagaStatus(type: String, outboxStatus: OutboxStatus, vararg sagaStatus: SagaStatus): MutableList<RestaurantApprovalOutboxMessage>

    fun findByTypeAndSagaIdAndSagaStatus(type: String, sagaId: UUID, vararg sagaStatus: SagaStatus): RestaurantApprovalOutboxMessage?

    fun deleteByTypeAndOutboxStatusAndSagaStatus(type: String, outboxStatus: OutboxStatus, vararg sagaStatus: SagaStatus)

    /**
     * Locks and returns, oldest first, at most [limit] rows of [type] with [outboxStatus] and one of [sagaStatus], skipping the rows another transaction holds.
     * Call it in a transaction: the locks last until it ends.
     */
    fun claim(type: String, outboxStatus: OutboxStatus, limit: Int, vararg sagaStatus: SagaStatus): List<RestaurantApprovalOutboxMessage>

}