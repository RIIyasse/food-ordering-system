package com.ilyasse.foodordering.restaurant.domain

/**
 * The approval rules. A rule that fails does not throw: it adds a message to [failureMessages],
 * and the order is rejected with a [com.ilyasse.foodordering.restaurant.domain.OrderRejectedEvent].
 */
interface RestaurantDomainService {
    fun validateOrder(restaurant: Restaurant, failureMessages: MutableList<String>): OrderApprovalEvent
}
