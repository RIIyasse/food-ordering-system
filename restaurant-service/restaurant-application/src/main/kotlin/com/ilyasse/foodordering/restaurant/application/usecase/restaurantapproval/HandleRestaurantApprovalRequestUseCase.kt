package com.ilyasse.foodordering.restaurant.application.usecase.restaurantapproval

import com.ilyasse.foodordering.restaurant.application.usecase.restaurantapproval.dto.RestaurantApprovalRequest

/** Input port: the approval requests order-service sends through the message bus. */
interface HandleRestaurantApprovalRequestUseCase {
    /** Checks the paid order against the restaurant's data and approves or rejects it. */
    fun approveOrder(restaurantApprovalRequest: RestaurantApprovalRequest)
}
