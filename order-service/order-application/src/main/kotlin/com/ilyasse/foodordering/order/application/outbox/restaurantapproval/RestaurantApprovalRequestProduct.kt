package com.ilyasse.foodordering.order.application.outbox.restaurantapproval

import com.fasterxml.jackson.annotation.JsonProperty

data class RestaurantApprovalRequestProduct(
    @JsonProperty
    var id: String,
    @JsonProperty
    var quantity: Int
)