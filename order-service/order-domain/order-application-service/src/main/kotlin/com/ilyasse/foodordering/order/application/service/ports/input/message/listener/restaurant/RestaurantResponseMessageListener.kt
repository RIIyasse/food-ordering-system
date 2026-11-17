package com.ilyasse.foodordering.order.application.service.ports.input.message.listener.restaurant

import com.ilyasse.foodordering.order.application.service.dto.message.RestaurantApprovalResponse

interface RestaurantResponseMessageListener {
    fun orderApproved(restrautantApprovalResponse: RestaurantApprovalResponse)
    fun orderRejected(restrautantApprovalResponse: RestaurantApprovalResponse)
}