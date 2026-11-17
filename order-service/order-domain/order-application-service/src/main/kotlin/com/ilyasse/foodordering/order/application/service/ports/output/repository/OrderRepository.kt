package com.ilyasse.foodordering.order.application.service.ports.output.repository

import com.ilyasse.foodordering.order.domain.core.entity.Order
import com.ilyasse.foodordering.order.domain.core.valueobject.TrackingID

interface OrderRepository {
    fun save(order: Order) : Order
    fun findByTrackingId(trackingId: TrackingID): Order?
}