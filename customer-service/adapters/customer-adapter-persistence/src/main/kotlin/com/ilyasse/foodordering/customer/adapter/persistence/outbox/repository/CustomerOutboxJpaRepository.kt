package com.ilyasse.foodordering.customer.adapter.persistence.outbox.repository

import com.ilyasse.foodordering.customer.adapter.persistence.outbox.entity.CustomerOutboxEntity
import com.ilyasse.foodordering.outbox.OutboxStatus
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import java.util.UUID

interface CustomerOutboxJpaRepository : JpaRepository<CustomerOutboxEntity, UUID> {

    fun findByOutboxStatusOrderByCreatedAt(outboxStatus: OutboxStatus): List<CustomerOutboxEntity>

    fun deleteByOutboxStatus(outboxStatus: OutboxStatus)

    /**
     * Locks and returns, oldest first, at most [limit] rows with [outboxStatus], skipping the rows another transaction has
     * locked (another instance's relay): two relays never get the same row. The locks last until the caller's
     * transaction ends.
     */
    @Query(
        nativeQuery = true,
        value = """
            SELECT * FROM customer_outbox
            WHERE outbox_status = CAST(:outboxStatus AS outbox_status)
            ORDER BY created_at
            LIMIT :limit
            FOR UPDATE SKIP LOCKED
        """,
    )
    fun claim(@Param("outboxStatus") outboxStatus: String, @Param("limit") limit: Int): List<CustomerOutboxEntity>
}
