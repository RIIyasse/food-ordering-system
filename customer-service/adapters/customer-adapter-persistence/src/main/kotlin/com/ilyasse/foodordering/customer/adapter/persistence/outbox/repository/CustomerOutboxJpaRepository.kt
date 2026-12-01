package com.ilyasse.foodordering.customer.adapter.persistence.outbox.repository

import com.ilyasse.foodordering.customer.adapter.persistence.outbox.entity.CustomerOutboxEntity
import com.ilyasse.foodordering.outbox.OutboxStatus
import org.springframework.data.jpa.repository.JpaRepository
import java.util.UUID

interface CustomerOutboxJpaRepository : JpaRepository<CustomerOutboxEntity, UUID> {

    fun findByOutboxStatusOrderByCreatedAt(outboxStatus: OutboxStatus): List<CustomerOutboxEntity>

    fun deleteByOutboxStatus(outboxStatus: OutboxStatus)
}
