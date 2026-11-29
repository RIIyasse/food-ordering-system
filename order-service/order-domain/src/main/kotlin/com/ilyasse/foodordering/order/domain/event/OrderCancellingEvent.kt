package com.ilyasse.foodordering.order.domain.event

import com.ilyasse.foodordering.common.domain.valueobject.OrderId
import com.ilyasse.foodordering.order.domain.entity.Order
import java.util.UUID
import kotlin.time.Clock
import kotlin.time.Instant

/**
 * The restaurant rejected a paid order, which is now CANCELLING.
 * Sent to payment-service to ask for a refund. The order is CANCELLED once the refund comes back.
 */
class OrderCancellingEvent(
    override val aggregateId: OrderId,
    val order: Order,
    override val eventId: UUID = UUID.randomUUID(),
    override val occuredAt: Instant = Clock.System.now()
) : OrderEvent {
}