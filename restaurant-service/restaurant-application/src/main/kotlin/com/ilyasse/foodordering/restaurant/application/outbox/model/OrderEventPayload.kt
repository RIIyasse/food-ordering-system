package com.ilyasse.foodordering.restaurant.application.outbox.model

import com.ilyasse.foodordering.common.domain.valueobject.OrderApprovalStatus
import java.time.Instant
import java.util.UUID

/**
 * The approval response for the order service, as stored in the outbox table (a JSON column).
 * [createdAt] is a java.time.Instant, not kotlin.time.Instant: Jackson reads and writes java.time types natively.
 */
data class OrderEventPayload(
    val orderId: UUID,
    val restaurantId: UUID,
    val createdAt: Instant,
    val orderApprovalStatus: OrderApprovalStatus,
    val failureMessages: List<String> = emptyList(),
)
