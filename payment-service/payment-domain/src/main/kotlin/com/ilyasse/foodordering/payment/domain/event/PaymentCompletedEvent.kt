package com.ilyasse.foodordering.payment.domain.event

import com.ilyasse.foodordering.payment.domain.entity.Payment
import com.ilyasse.foodordering.payment.domain.valueobject.PaymentId
import java.util.UUID
import kotlin.time.Clock
import kotlin.time.Instant

class PaymentCompletedEvent(
    override val aggregateId: PaymentId,
    override val payment: Payment,
    override val eventId: UUID = UUID.randomUUID(),
    override val occuredAt: Instant = Clock.System.now(),
) : PaymentEvent {
    override val failureMessages: List<String> = emptyList()
}
