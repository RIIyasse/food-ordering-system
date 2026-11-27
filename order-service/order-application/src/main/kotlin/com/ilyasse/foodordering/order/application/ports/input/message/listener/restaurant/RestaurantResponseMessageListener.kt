package com.ilyasse.foodordering.order.application.ports.input.message.listener.restaurant

import com.ilyasse.foodordering.order.application.dto.message.RestaurantApprovalResponse

interface RestaurantResponseMessageListener {
    fun orderApproved(restrautantApprovalResponse: RestaurantApprovalResponse)
    fun orderRejected(restrautantApprovalResponse: RestaurantApprovalResponse)
}