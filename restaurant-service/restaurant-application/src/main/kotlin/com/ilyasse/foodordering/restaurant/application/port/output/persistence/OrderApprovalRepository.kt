package com.ilyasse.foodordering.restaurant.application.port.output.persistence

import com.ilyasse.foodordering.restaurant.domain.entity.OrderApproval

interface OrderApprovalRepository {
    fun save(orderApproval: OrderApproval): OrderApproval
}
