package com.ilyasse.foodordering.order.application.messaging.paymentresponse

import com.ilyasse.foodordering.order.application.messaging.paymentresponse.dto.PaymentResponse

/** Answers of payment-service on the payment-response topic. See docs/saga.md. */
interface PaymentResponseMessageListener {
    /** The price was taken from the customer's credit: the order is PAID and goes to the restaurant. */
    fun paymentCompleted(paymentResponse: PaymentResponse)

    /** The payment could not be made (not enough credit, ...): the order is CANCELLED, nothing to undo. */
    fun paymentFailed(paymentResponse: PaymentResponse)

    /** The price of a rejected order was given back: the CANCELLING order is CANCELLED. */
    fun paymentRefunded(paymentResponse: PaymentResponse)
}
