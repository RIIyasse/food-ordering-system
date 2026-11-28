package com.ilyasse.foodordering.restaurant.domain

import com.ilyasse.foodordering.restaurant.domain.entity.Restaurant
import com.ilyasse.foodordering.restaurant.domain.event.OrderApprovalEvent

/**
 * The approval rules. A rule that fails does not throw: it adds a message to [failureMessages],
 * and the order is rejected with a [com.ilyasse.foodordering.restaurant.domain.event.OrderRejectedEvent].
 */
interface RestaurantDomainService {
    fun validateOrder(restaurant: Restaurant, failureMessages: MutableList<String>): OrderApprovalEvent
}
