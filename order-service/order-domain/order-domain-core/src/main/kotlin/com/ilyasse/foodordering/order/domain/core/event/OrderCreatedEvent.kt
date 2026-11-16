package com.ilyasse.foodordering.order.domain.core.event

import com.ilyasse.foodordering.common.domain.ddd.event.DomainEvent
import com.ilyasse.foodordering.common.domain.valueobject.OrderID
import java.util.UUID
import kotlin.time.Clock
import kotlin.time.Instant

class OrderCreatedEvent(
    override val aggregateId: OrderID,
    override val eventId: UUID = UUID.randomUUID(),
    override val occuredAt: Instant = Clock.System.now()
) : OrderEvent  {
}