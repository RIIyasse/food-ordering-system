package com.ilyasse.foodordering.payment.domain

import com.ilyasse.foodordering.payment.domain.entity.CreditEntry
import com.ilyasse.foodordering.payment.domain.entity.CreditHistory
import com.ilyasse.foodordering.payment.domain.entity.Payment
import com.ilyasse.foodordering.payment.domain.event.PaymentEvent

/**
 * The payment rules. A rule that fails does not throw: it adds a message to [failureMessages],
 * and the payment ends as FAILED with a [com.ilyasse.foodordering.payment.domain.event.PaymentFailedEvent].
 * The new credit movement is appended to [creditHistories].
 */
interface PaymentDomainService {
    fun validateAndInitiatePayment(
        payment: Payment,
        creditEntry: CreditEntry,
        creditHistories: MutableList<CreditHistory>,
        failureMessages: MutableList<String>,
    ): PaymentEvent

    fun validateAndCancelPayment(
        payment: Payment,
        creditEntry: CreditEntry,
        creditHistories: MutableList<CreditHistory>,
        failureMessages: MutableList<String>,
    ): PaymentEvent
}
