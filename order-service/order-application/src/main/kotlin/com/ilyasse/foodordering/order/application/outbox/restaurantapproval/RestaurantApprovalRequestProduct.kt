package com.ilyasse.foodordering.order.application.outbox.restaurantapproval


data class RestaurantApprovalRequestProduct(
    var id: String,
    var quantity: Int
)