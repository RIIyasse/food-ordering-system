package com.ilyasse.foodordering.restaurant.application.messaging.restaurantapproval

import com.ilyasse.foodordering.restaurant.application.messaging.restaurantapproval.dto.RestaurantApprovalRequest
import org.springframework.stereotype.Service
import org.springframework.validation.annotation.Validated

@Validated
@Service
internal class RestaurantApprovalRequestHandler(
    private val restaurantApprovalRequestHelper: RestaurantApprovalRequestHelper,
) : RestaurantApprovalRequestMessageListener {

    override fun approveOrder(restaurantApprovalRequest: RestaurantApprovalRequest) =
        restaurantApprovalRequestHelper.persistOrderApproval(restaurantApprovalRequest)
}
