package com.ilyasse.foodordering.payment.adapter.persistence.outbox.order.repository

import com.ilyasse.foodordering.common.domain.valueobject.PaymentStatus
import com.ilyasse.foodordering.outbox.OutboxStatus
import com.ilyasse.foodordering.payment.adapter.persistence.outbox.order.entity.OrderOutboxEntity
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import java.util.UUID

interface OrderOutboxJpaRepository : JpaRepository<OrderOutboxEntity, UUID> {

    fun findByTypeAndOutboxStatus(type: String, outboxStatus: OutboxStatus): List<OrderOutboxEntity>

    fun findByTypeAndSagaIdAndPaymentStatusAndOutboxStatus(
        type: String,
        sagaId: UUID,
        paymentStatus: PaymentStatus,
        outboxStatus: OutboxStatus,
    ): OrderOutboxEntity?

    fun findFirstByTypeAndSagaIdAndPaymentStatusOrderByCreatedAt(
        type: String,
        sagaId: UUID,
        paymentStatus: PaymentStatus,
    ): OrderOutboxEntity?

    fun deleteByTypeAndOutboxStatus(type: String, outboxStatus: OutboxStatus)

    /**
     * Locks and returns, oldest first, at most [limit] rows of [type] with [outboxStatus], skipping the rows another transaction has
     * locked (another instance's relay): two relays never get the same row. The locks last until the caller's
     * transaction ends.
     */
    @Query(
        nativeQuery = true,
        value = """
            SELECT * FROM order_outbox
            WHERE type = :type AND outbox_status = CAST(:outboxStatus AS outbox_status)
            ORDER BY created_at
            LIMIT :limit
            FOR UPDATE SKIP LOCKED
        """,
    )
    fun claim(@Param("type") type: String, @Param("outboxStatus") outboxStatus: String, @Param("limit") limit: Int): List<OrderOutboxEntity>
}
