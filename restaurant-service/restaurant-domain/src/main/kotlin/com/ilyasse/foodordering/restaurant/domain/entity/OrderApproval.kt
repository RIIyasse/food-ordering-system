package com.ilyasse.foodordering.restaurant.domain.entity

import com.ilyasse.foodordering.common.domain.ddd.DDDEntity
import com.ilyasse.foodordering.common.domain.valueobject.OrderApprovalStatus
import com.ilyasse.foodordering.common.domain.valueobject.OrderId
import com.ilyasse.foodordering.common.domain.valueobject.RestaurantId
import com.ilyasse.foodordering.restaurant.domain.valueobject.OrderApprovalId

/** The restaurant's answer to an order: APPROVED or REJECTED. */
class OrderApproval(
    val restaurantId: RestaurantId,
    val orderId: OrderId,
    val approvalStatus: OrderApprovalStatus,
    id: OrderApprovalId = OrderApprovalId.new(),
) : DDDEntity<OrderApprovalId>(id)
