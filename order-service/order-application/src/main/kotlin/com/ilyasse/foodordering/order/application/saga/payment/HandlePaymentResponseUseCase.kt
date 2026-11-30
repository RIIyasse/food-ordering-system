package com.ilyasse.foodordering.order.application.saga.payment

import com.ilyasse.foodordering.order.application.saga.payment.dto.PaymentResponse

/** Input port: the answers of payment-service to our payment requests. See docs/saga.md. */
interface HandlePaymentResponseUseCase {
    /** The price was taken from the customer's credit: the order is PAID and goes to the restaurant. */
    fun paymentCompleted(paymentResponse: PaymentResponse)

    /** The payment could not be made (not enough credit, ...): the order is CANCELLED, nothing to undo. */
    fun paymentFailed(paymentResponse: PaymentResponse)

    /** The price of a rejected order was given back: the CANCELLING order is CANCELLED. */
    fun paymentRefunded(paymentResponse: PaymentResponse)
}
