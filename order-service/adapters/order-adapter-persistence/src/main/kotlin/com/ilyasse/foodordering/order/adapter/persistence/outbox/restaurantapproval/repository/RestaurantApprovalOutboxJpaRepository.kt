package com.ilyasse.foodordering.order.adapter.persistence.outbox.restaurantapproval.repository

import com.ilyasse.foodordering.order.adapter.persistence.outbox.restaurantapproval.entity.RestaurantApprovalOutboxEntity
import com.ilyasse.foodordering.outbox.OutboxStatus
import com.ilyasse.foodordering.saga.SagaStatus
import org.springframework.data.jpa.repository.JpaRepository
import java.util.UUID

interface RestaurantApprovalOutboxJpaRepository : JpaRepository<RestaurantApprovalOutboxEntity, UUID> {

    fun findByTypeAndOutboxStatusAndSagaStatusIn(
        type: String, outboxStatus: OutboxStatus, sagaStatus: Collection<SagaStatus>
    ): List<RestaurantApprovalOutboxEntity>

    // The unique index on (type, saga_id, saga_status) allows one row per status, and a saga has a single row
    // per outbox table, so at most one row matches.
    fun findByTypeAndSagaIdAndSagaStatusIn(
        type: String, sagaId: UUID, sagaStatus: Collection<SagaStatus>
    ): RestaurantApprovalOutboxEntity?

    fun deleteByTypeAndOutboxStatusAndSagaStatusIn(type: String, outboxStatus: OutboxStatus, sagaStatus: Collection<SagaStatus>)
}
