package com.ilyasse.foodordering.restaurant.adapter.persistence.orderapproval

import com.ilyasse.foodordering.common.domain.valueobject.OrderId
import com.ilyasse.foodordering.common.domain.valueobject.RestaurantId

import com.ilyasse.foodordering.restaurant.domain.OrderApproval
import com.ilyasse.foodordering.restaurant.domain.OrderApprovalId
import org.springframework.stereotype.Component

@Component
class OrderApprovalDataAccessMapper {

    fun orderApprovalToOrderApprovalEntity(orderApproval: OrderApproval): OrderApprovalEntity = OrderApprovalEntity(
        id = orderApproval.id.value,
        restaurantId = orderApproval.restaurantId.value,
        orderId = orderApproval.orderId.value,
        status = orderApproval.approvalStatus,
    )

    fun orderApprovalEntityToOrderApproval(orderApprovalEntity: OrderApprovalEntity): OrderApproval = OrderApproval(
        id = OrderApprovalId(orderApprovalEntity.id),
        restaurantId = RestaurantId(orderApprovalEntity.restaurantId),
        orderId = OrderId(orderApprovalEntity.orderId),
        approvalStatus = orderApprovalEntity.status,
    )
}
