package com.ilyasse.foodordering.payment.domain

import java.util.UUID
import kotlin.time.Clock
import kotlin.time.Instant

class PaymentFailedEvent(
    override val aggregateId: PaymentId,
    override val payment: Payment,
    override val failureMessages: List<String>,
    override val eventId: UUID = UUID.randomUUID(),
    override val occuredAt: Instant = Clock.System.now(),
) : PaymentEvent
