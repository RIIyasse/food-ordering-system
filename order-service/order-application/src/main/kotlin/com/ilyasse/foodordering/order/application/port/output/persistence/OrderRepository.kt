package com.ilyasse.foodordering.order.application.port.output.persistence

import com.ilyasse.foodordering.order.domain.entity.Order
import com.ilyasse.foodordering.order.domain.valueobject.TrackingId

interface OrderRepository {
    fun save(order: Order) : Order
    fun findByTrackingId(trackingId: TrackingId): Order?
}