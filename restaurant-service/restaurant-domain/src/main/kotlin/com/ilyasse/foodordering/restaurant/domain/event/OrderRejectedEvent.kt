package com.ilyasse.foodordering.restaurant.domain.event

import com.ilyasse.foodordering.common.domain.valueobject.RestaurantId
import com.ilyasse.foodordering.restaurant.domain.entity.OrderApproval
import java.util.UUID
import kotlin.time.Clock
import kotlin.time.Instant

class OrderRejectedEvent(
    override val aggregateId: RestaurantId,
    override val orderApproval: OrderApproval,
    override val failureMessages: List<String>,
    override val eventId: UUID = UUID.randomUUID(),
    override val occuredAt: Instant = Clock.System.now(),
) : OrderApprovalEvent
