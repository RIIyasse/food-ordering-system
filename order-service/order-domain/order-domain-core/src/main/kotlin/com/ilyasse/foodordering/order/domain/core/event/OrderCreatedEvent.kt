package com.ilyasse.foodordering.order.domain.core.event

import com.ilyasse.foodordering.common.domain.ddd.event.DomainEvent
import com.ilyasse.foodordering.common.domain.valueobject.OrderID
import com.ilyasse.foodordering.order.domain.core.entity.Order
import java.util.UUID
import kotlin.time.Clock
import kotlin.time.Instant

class OrderCreatedEvent(
    override val aggregateId: OrderID,
    val order: Order,
    override val eventId: UUID = UUID.randomUUID(),
    override val occuredAt: Instant = Clock.System.now(),
) : OrderEvent  {
}