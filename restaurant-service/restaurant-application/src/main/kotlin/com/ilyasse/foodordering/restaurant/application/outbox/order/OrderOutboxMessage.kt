package com.ilyasse.foodordering.restaurant.application.outbox.order

import com.ilyasse.foodordering.common.domain.valueobject.OrderApprovalStatus
import com.ilyasse.foodordering.outbox.OutboxStatus
import java.util.UUID
import kotlin.time.Instant

/**
 * One row of the order outbox: a [RestaurantApprovalResponsePayload] waiting to be sent to order-service.
 * [version] is the optimistic lock: an update made from a stale copy of the row fails.
 */
data class OrderOutboxMessage(
    val id: UUID,
    val sagaId: UUID,
    val createdAt: Instant,
    val processedAt: Instant?,
    val type: String,
    val payload: RestaurantApprovalResponsePayload,
    val approvalStatus: OrderApprovalStatus,
    val outboxStatus: OutboxStatus,
    val version: Int = 0,
    val attempts: Int = 0,
)
