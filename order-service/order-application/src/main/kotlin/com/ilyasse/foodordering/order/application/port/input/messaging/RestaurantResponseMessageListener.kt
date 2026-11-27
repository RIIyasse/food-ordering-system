package com.ilyasse.foodordering.order.application.port.input.messaging

import com.ilyasse.foodordering.order.application.port.input.messaging.dto.RestaurantApprovalResponse

interface RestaurantResponseMessageListener {
    fun orderApproved(restaurantApprovalResponse: RestaurantApprovalResponse)
    fun orderRejected(restaurantApprovalResponse: RestaurantApprovalResponse)
}