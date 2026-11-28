package com.ilyasse.foodordering.payment.domain.event

import com.ilyasse.foodordering.common.domain.ddd.event.DomainEvent
import com.ilyasse.foodordering.payment.domain.entity.Payment
import com.ilyasse.foodordering.payment.domain.valueobject.PaymentId

/** Outcome of a payment request: completed, cancelled or failed. */
sealed interface PaymentEvent : DomainEvent<PaymentId> {
    val payment: Payment
    val failureMessages: List<String>
}
