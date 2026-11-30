package com.ilyasse.foodordering.restaurant.adapter.persistence.outbox.order.repository

import com.ilyasse.foodordering.outbox.OutboxStatus
import com.ilyasse.foodordering.restaurant.adapter.persistence.outbox.order.entity.OrderOutboxEntity
import org.springframework.data.jpa.repository.JpaRepository
import java.util.UUID

interface OrderOutboxJpaRepository : JpaRepository<OrderOutboxEntity, UUID> {

    fun findByTypeAndOutboxStatus(type: String, outboxStatus: OutboxStatus): List<OrderOutboxEntity>

    fun findByTypeAndSagaIdAndOutboxStatus(type: String, sagaId: UUID, outboxStatus: OutboxStatus): OrderOutboxEntity?

    fun deleteByTypeAndOutboxStatus(type: String, outboxStatus: OutboxStatus)
}
