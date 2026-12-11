package com.ilyasse.foodordering.restaurant.domain

import com.ilyasse.foodordering.common.domain.ddd.event.DomainEvent
import com.ilyasse.foodordering.common.domain.valueobject.RestaurantId

/** The restaurant's decision on an order: approved or rejected. */
sealed interface OrderApprovalEvent : DomainEvent<RestaurantId> {
    val orderApproval: OrderApproval
    val failureMessages: List<String>
}
