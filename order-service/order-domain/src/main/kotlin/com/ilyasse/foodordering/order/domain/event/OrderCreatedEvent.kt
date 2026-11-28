package com.ilyasse.foodordering.order.domain.event

import com.ilyasse.foodordering.common.domain.ddd.event.DomainEvent
import com.ilyasse.foodordering.common.domain.valueobject.OrderId
import com.ilyasse.foodordering.common.domain.valueobject.OrderStatus
import com.ilyasse.foodordering.order.domain.entity.Order
import java.util.UUID
import kotlin.time.Clock
import kotlin.time.Instant

class OrderCreatedEvent(
    override val aggregateId: OrderId,
    val order: Order,
    override val eventId: UUID = UUID.randomUUID(),
    override val occuredAt: Instant = Clock.System.now(),
) : OrderEvent  {
    fun getTrackingId() : UUID = order.trackingId.value
    fun getOrderStatus(): OrderStatus = order.orderStatus
}