package com.ilyasse.foodordering.order.adapter.persistence.outbox.restaurantapproval.repository

import com.ilyasse.foodordering.order.adapter.persistence.outbox.restaurantapproval.entity.RestaurantApprovalOutboxEntity
import com.ilyasse.foodordering.outbox.OutboxStatus
import com.ilyasse.foodordering.saga.SagaStatus
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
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

    /**
     * Locks and returns, oldest first, at most [limit] rows of [type] with [outboxStatus] and one of [sagaStatuses],
     * skipping the rows another transaction has locked (another instance's relay): two relays never get the same row.
     * The locks last until the caller's transaction ends.
     */
    @Query(
        nativeQuery = true,
        value = """
            SELECT * FROM restaurant_approval_outbox
            WHERE type = :type AND outbox_status = CAST(:outboxStatus AS outbox_status) AND saga_status IN (:sagaStatuses)
            ORDER BY created_at
            LIMIT :limit
            FOR UPDATE SKIP LOCKED
        """,
    )
    fun claim(@Param("type") type: String, @Param("outboxStatus") outboxStatus: String, @Param("sagaStatuses") sagaStatuses: Collection<String>, @Param("limit") limit: Int): List<RestaurantApprovalOutboxEntity>
}
