package com.ilyasse.foodordering.order.application.saga

import com.ilyasse.foodordering.order.application.port.input.messaging.dto.RestaurantApprovalResponse
import com.ilyasse.foodordering.order.application.port.input.messaging.RestaurantResponseMessageListener
import org.springframework.stereotype.Service
import org.springframework.validation.annotation.Validated

@Validated
@Service
internal class RestaurantApprovalHandler : RestaurantResponseMessageListener {
    override fun orderApproved(restaurantApprovalResponse: RestaurantApprovalResponse) {
        TODO("Not yet implemented")
    }

    override fun orderRejected(restaurantApprovalResponse: RestaurantApprovalResponse) {
        TODO("Not yet implemented")
    }
}