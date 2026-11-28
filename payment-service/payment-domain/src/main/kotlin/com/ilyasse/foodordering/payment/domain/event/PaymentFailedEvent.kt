package com.ilyasse.foodordering.payment.domain.event

import com.ilyasse.foodordering.payment.domain.entity.Payment
import com.ilyasse.foodordering.payment.domain.valueobject.PaymentId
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
