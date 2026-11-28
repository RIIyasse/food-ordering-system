package com.ilyasse.foodordering.payment.application.messaging.paymentrequest

import com.ilyasse.foodordering.payment.application.messaging.paymentrequest.dto.PaymentRequest
import org.springframework.stereotype.Service
import org.springframework.validation.annotation.Validated

@Validated
@Service
internal class PaymentRequestHandler(
    private val paymentRequestHelper: PaymentRequestHelper,
) : PaymentRequestMessageListener {

    override fun completePayment(paymentRequest: PaymentRequest) =
        paymentRequestHelper.persistPayment(paymentRequest)

    override fun cancelPayment(paymentRequest: PaymentRequest) =
        paymentRequestHelper.persistCancelPayment(paymentRequest)
}
