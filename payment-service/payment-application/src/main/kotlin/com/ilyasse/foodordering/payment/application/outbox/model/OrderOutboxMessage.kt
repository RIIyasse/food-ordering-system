package com.ilyasse.foodordering.payment.application.outbox.model

import com.ilyasse.foodordering.common.domain.valueobject.PaymentStatus
import com.ilyasse.foodordering.outbox.OutboxStatus
import java.util.UUID
import kotlin.time.Instant

/**
 * A payment response waiting in the outbox table to be published to the order service.
 * [version] is the optimistic lock: two schedulers cannot both mark the same message as sent.
 */
data class OrderOutboxMessage(
    val id: UUID,
    val sagaId: UUID,
    val createdAt: Instant,
    val processedAt: Instant?,
    val type: String,
    val payload: OrderEventPayload,
    val paymentStatus: PaymentStatus,
    val outboxStatus: OutboxStatus,
    val version: Int = 0,
)
