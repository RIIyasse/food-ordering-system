package com.ilyasse.foodordering.restaurant.application.port

import com.ilyasse.foodordering.restaurant.domain.OrderApproval

interface OrderApprovalRepository {
    fun save(orderApproval: OrderApproval): OrderApproval
}
