package com.ilyasse.foodordering.order.application.outbox.restaurantapproval

import com.fasterxml.jackson.annotation.JsonProperty
import java.math.BigDecimal
import java.time.ZonedDateTime

/** A restaurant approval request: approve or reject this paid order. Stored as JSON in the restaurant approval outbox. */
data class RestaurantApprovalRequestPayload(
    @JsonProperty
    var orderId: String,
    @JsonProperty
    var restaurantId: String,
    @JsonProperty
    var price: BigDecimal,
    @JsonProperty
    var createdAt: ZonedDateTime,
    @JsonProperty
    var restaurantOrderStatus: String,
    @JsonProperty
    var products: List<RestaurantApprovalRequestProduct>
)