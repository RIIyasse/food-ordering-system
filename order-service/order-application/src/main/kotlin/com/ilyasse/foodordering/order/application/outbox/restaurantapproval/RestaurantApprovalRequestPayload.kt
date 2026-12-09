package com.ilyasse.foodordering.order.application.outbox.restaurantapproval

import java.math.BigDecimal
import java.time.ZonedDateTime

/** A restaurant approval request: approve or reject this paid order. Written to `outbox_event` as Avro. */
data class RestaurantApprovalRequestPayload(
    var orderId: String,
    var restaurantId: String,
    var price: BigDecimal,
    var createdAt: ZonedDateTime,
    var restaurantOrderStatus: String,
    var products: List<RestaurantApprovalRequestProduct>
)