package com.ilyasse.foodordering.order.application.messaging.restaurantresponse

import com.ilyasse.foodordering.order.application.messaging.restaurantresponse.dto.RestaurantApprovalResponse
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