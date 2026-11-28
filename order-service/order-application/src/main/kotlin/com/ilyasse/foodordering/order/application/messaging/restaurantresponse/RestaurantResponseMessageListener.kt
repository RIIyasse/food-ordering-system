package com.ilyasse.foodordering.order.application.messaging.restaurantresponse

import com.ilyasse.foodordering.order.application.messaging.restaurantresponse.dto.RestaurantApprovalResponse

interface RestaurantResponseMessageListener {
    fun orderApproved(restaurantApprovalResponse: RestaurantApprovalResponse)
    fun orderRejected(restaurantApprovalResponse: RestaurantApprovalResponse)
}