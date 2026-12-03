package com.ilyasse.foodordering.customer.application.outbox

import com.ilyasse.foodordering.outbox.OutboxStatus
import java.util.UUID
import kotlin.time.Instant

/**
 * One row of the customer outbox: a [CustomerEventPayload] waiting to be sent to the other services.
 * [processedAt] is set once the message bus has answered. [version] is the optimistic lock: an update made from a
 * stale copy of the row fails.
 */
data class CustomerOutboxMessage(
    val id: UUID,
    val createdAt: Instant,
    val processedAt: Instant?,
    val payload: CustomerEventPayload,
    val outboxStatus: OutboxStatus,
    val version: Int = 0,
    val attempts: Int = 0,
)
