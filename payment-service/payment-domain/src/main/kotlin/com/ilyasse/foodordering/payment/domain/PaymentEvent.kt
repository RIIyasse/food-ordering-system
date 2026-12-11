package com.ilyasse.foodordering.payment.domain

import com.ilyasse.foodordering.common.domain.ddd.event.DomainEvent

/** Outcome of a payment request: completed, cancelled or failed. */
sealed interface PaymentEvent : DomainEvent<PaymentId> {
    val payment: Payment
    val failureMessages: List<String>
}
