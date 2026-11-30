package com.ilyasse.foodordering.restaurant.application.port.output.persistence

import com.ilyasse.foodordering.outbox.OutboxStatus
import com.ilyasse.foodordering.restaurant.application.outbox.order.OrderOutboxMessage
import java.util.UUID

interface OrderOutboxRepository {
    fun save(orderOutboxMessage: OrderOutboxMessage): OrderOutboxMessage
    fun findByTypeAndOutboxStatus(type: String, outboxStatus: OutboxStatus): List<OrderOutboxMessage>
    fun findByTypeAndSagaIdAndOutboxStatus(type: String, sagaId: UUID, outboxStatus: OutboxStatus): OrderOutboxMessage?
    fun deleteByTypeAndOutboxStatus(type: String, outboxStatus: OutboxStatus)
}
