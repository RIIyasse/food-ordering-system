package com.ilyasse.foodordering.order.application.saga.restaurantapproval

import com.ilyasse.foodordering.order.application.saga.restaurantapproval.dto.RestaurantApprovalResponse

/** Input port: the answers of restaurant-service to our restaurant approval requests. See docs/saga.md. */
interface HandleRestaurantApprovalResponseUseCase {
    /** The restaurant accepted the paid order: the order is APPROVED and the saga ends. */
    fun orderApproved(restaurantApprovalResponse: RestaurantApprovalResponse)

    /** The restaurant refused the paid order: the order is CANCELLING until payment-service refunds it. */
    fun orderRejected(restaurantApprovalResponse: RestaurantApprovalResponse)
}
