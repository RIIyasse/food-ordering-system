package com.ilyasse.foodordering.order.application.port

import com.ilyasse.foodordering.common.domain.valueobject.OrderId
import com.ilyasse.foodordering.order.domain.Order
import com.ilyasse.foodordering.order.domain.TrackingId

interface OrderRepository {
    fun save(order: Order) : Order
    fun findByTrackingId(trackingId: TrackingId): Order?
    fun findById(id: OrderId): Order?
}