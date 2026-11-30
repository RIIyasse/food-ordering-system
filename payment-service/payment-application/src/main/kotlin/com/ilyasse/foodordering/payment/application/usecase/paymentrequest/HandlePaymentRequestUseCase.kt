package com.ilyasse.foodordering.payment.application.usecase.paymentrequest

import com.ilyasse.foodordering.payment.application.usecase.paymentrequest.dto.PaymentRequest

/** Input port: the payment requests order-service sends through the message bus. */
interface HandlePaymentRequestUseCase {
    /** Takes the price of the order from the customer's credit (PENDING request). */
    fun completePayment(paymentRequest: PaymentRequest)

    /** Gives the price of a rejected order back to the customer (CANCELLED request). */
    fun cancelPayment(paymentRequest: PaymentRequest)
}
