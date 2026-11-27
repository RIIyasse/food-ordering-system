package com.ilyasse.foodordering.order.application.saga

import com.ilyasse.foodordering.order.application.port.input.messaging.dto.PaymentResponse
import com.ilyasse.foodordering.order.application.port.input.messaging.PaymentResponseMessageListener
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