package com.ilyasse.foodordering.payment.application.messaging.paymentrequest

import com.ilyasse.foodordering.payment.application.messaging.paymentrequest.dto.PaymentRequest

/** Input port: the payment requests the order service sends through the message bus. */
interface PaymentRequestMessageListener {
    fun completePayment(paymentRequest: PaymentRequest)
    fun cancelPayment(paymentRequest: PaymentRequest)
}
