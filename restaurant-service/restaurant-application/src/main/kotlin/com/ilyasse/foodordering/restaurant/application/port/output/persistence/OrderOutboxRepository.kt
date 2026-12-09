package com.ilyasse.foodordering.restaurant.application.port.output.persistence

import com.ilyasse.foodordering.outbox.OutboxStatus
import com.ilyasse.foodordering.restaurant.application.outbox.order.OrderOutboxMessage
import java.util.UUID

interface OrderOutboxRepository {
    fun save(orderOutboxMessage: OrderOutboxMessage): OrderOutboxMessage
    fun findByTypeAndOutboxStatus(type: String, outboxStatus: OutboxStatus): List<OrderOutboxMessage>
    fun findByTypeAndSagaIdAndOutboxStatus(type: String, sagaId: UUID, outboxStatus: OutboxStatus): OrderOutboxMessage?
    /** The oldest row of [type] for the saga [sagaId], whatever its outbox status. */
    fun findFirstByTypeAndSagaId(type: String, sagaId: UUID): OrderOutboxMessage?
    fun deleteByTypeAndOutboxStatus(type: String, outboxStatus: OutboxStatus)

    /**
     * Locks and returns, oldest first, at most [limit] rows of [type] with [outboxStatus], skipping the rows another transaction holds.
     * Call it in a transaction: the locks last until it ends.
     */
    fun claim(type: String, outboxStatus: OutboxStatus, limit: Int): List<OrderOutboxMessage>
}
