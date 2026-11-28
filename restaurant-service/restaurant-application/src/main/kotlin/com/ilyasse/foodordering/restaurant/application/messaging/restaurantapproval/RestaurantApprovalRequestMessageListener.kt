package com.ilyasse.foodordering.restaurant.application.messaging.restaurantapproval

import com.ilyasse.foodordering.restaurant.application.messaging.restaurantapproval.dto.RestaurantApprovalRequest

/** Input port: the approval requests the order service sends through the message bus. */
interface RestaurantApprovalRequestMessageListener {
    fun approveOrder(restaurantApprovalRequest: RestaurantApprovalRequest)
}
