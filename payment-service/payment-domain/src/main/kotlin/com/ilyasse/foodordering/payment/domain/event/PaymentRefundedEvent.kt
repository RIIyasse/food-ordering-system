package com.ilyasse.foodordering.payment.domain.event

import com.ilyasse.foodordering.payment.domain.entity.Payment
import com.ilyasse.foodordering.payment.domain.valueobject.PaymentId
import java.util.UUID
import kotlin.time.Clock
import kotlin.time.Instant

/**
 * The price of a cancelled order was given back to the customer as credit.
 * Sent to order-service with the PaymentStatus CANCELLED.
 */
class PaymentRefundedEvent(
    override val aggregateId: PaymentId,
    override val payment: Payment,
    override val eventId: UUID = UUID.randomUUID(),
    override val occuredAt: Instant = Clock.System.now(),
) : PaymentEvent {
    override val failureMessages: List<String> = emptyList()
}
