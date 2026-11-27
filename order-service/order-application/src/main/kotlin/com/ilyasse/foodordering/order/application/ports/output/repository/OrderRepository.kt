package com.ilyasse.foodordering.order.application.ports.output.repository

import com.ilyasse.foodordering.order.domain.entity.Order
import com.ilyasse.foodordering.order.domain.valueobject.TrackingId

interface OrderRepository {
    fun save(order: Order) : Order
    fun findByTrackingId(trackingId: TrackingId): Order?
}