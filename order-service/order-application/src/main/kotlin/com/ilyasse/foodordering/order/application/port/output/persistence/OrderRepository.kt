package com.ilyasse.foodordering.order.application.port.output.persistence

import com.ilyasse.foodordering.common.domain.valueobject.OrderId
import com.ilyasse.foodordering.order.domain.entity.Order
import com.ilyasse.foodordering.order.domain.valueobject.TrackingId

interface OrderRepository {
    fun save(order: Order) : Order
    fun findByTrackingId(trackingId: TrackingId): Order?
    fun findById(id: OrderId): Order?
}