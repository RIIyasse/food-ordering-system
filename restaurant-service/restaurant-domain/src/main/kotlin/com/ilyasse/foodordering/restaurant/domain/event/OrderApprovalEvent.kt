package com.ilyasse.foodordering.restaurant.domain.event

import com.ilyasse.foodordering.common.domain.ddd.event.DomainEvent
import com.ilyasse.foodordering.common.domain.valueobject.RestaurantId
import com.ilyasse.foodordering.restaurant.domain.entity.OrderApproval

/** The restaurant's decision on an order: approved or rejected. */
sealed interface OrderApprovalEvent : DomainEvent<RestaurantId> {
    val orderApproval: OrderApproval
    val failureMessages: List<String>
}
