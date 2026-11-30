package com.ilyasse.foodordering.restaurant.application.outbox.order

import com.ilyasse.foodordering.common.domain.valueobject.OrderApprovalStatus
import java.time.Instant
import java.util.UUID

/**
 * An approval response for order-service, as stored in the order outbox (a JSON column).
 * [createdAt] is a java.time.Instant, not kotlin.time.Instant: Jackson reads and writes java.time types natively.
 */
data class RestaurantApprovalResponsePayload(
    val orderId: UUID,
    val restaurantId: UUID,
    val createdAt: Instant,
    val orderApprovalStatus: OrderApprovalStatus,
    val failureMessages: List<String> = emptyList(),
)
