package com.ilyasse.foodordering.customer.application.port.output.persistence

import com.ilyasse.foodordering.customer.application.outbox.CustomerOutboxMessage
import com.ilyasse.foodordering.outbox.OutboxStatus

interface CustomerOutboxRepository {
    fun save(customerOutboxMessage: CustomerOutboxMessage): CustomerOutboxMessage

    /** Oldest first: the events of one customer must reach the topic in the order they happened. */
    fun findByOutboxStatus(outboxStatus: OutboxStatus): List<CustomerOutboxMessage>

    fun deleteByOutboxStatus(outboxStatus: OutboxStatus)
}
