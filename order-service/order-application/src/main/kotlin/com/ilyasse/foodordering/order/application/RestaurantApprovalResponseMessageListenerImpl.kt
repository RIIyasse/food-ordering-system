package com.ilyasse.foodordering.order.application

import com.ilyasse.foodordering.order.application.dto.message.RestaurantApprovalResponse
import com.ilyasse.foodordering.order.application.ports.input.message.listener.restaurant.RestaurantResponseMessageListener
import org.springframework.stereotype.Service
import org.springframework.validation.annotation.Validated

@Validated
@Service
class RestaurantApprovalResponseMessageListenerImpl : RestaurantResponseMessageListener {
    override fun orderApproved(restrautantApprovalResponse: RestaurantApprovalResponse) {
        TODO("Not yet implemented")
    }

    override fun orderRejected(restrautantApprovalResponse: RestaurantApprovalResponse) {
        TODO("Not yet implemented")
    }
}