package com.ilyasse.foodordering.order.application.messaging.paymentresponse

import com.ilyasse.foodordering.order.application.messaging.paymentresponse.dto.PaymentResponse
import org.springframework.stereotype.Service
import org.springframework.validation.annotation.Validated

@Validated
@Service
internal class PaymentResponseHandler : PaymentResponseMessageListener {

    override fun paymentCompleted(paymentResponse: PaymentResponse) {
        TODO("Not yet implemented")
    }

    override fun paymentCancelled(paymentResponse: PaymentResponse) {
        TODO("Not yet implemented")
    }
}