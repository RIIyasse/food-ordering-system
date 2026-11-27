package com.ilyasse.foodordering.order.application

import com.ilyasse.foodordering.order.application.dto.message.PaymentResponse
import com.ilyasse.foodordering.order.application.ports.input.message.listener.payment.PaymentResponseMessageListener
import org.springframework.stereotype.Service
import org.springframework.validation.annotation.Validated

@Validated
@Service
class PaymentResponseMessageListenerImpl : PaymentResponseMessageListener {

    override fun paymentCompleted(paymentResponse: PaymentResponse) {
        TODO("Not yet implemented")
    }

    override fun paymentCancelled(paymentResponse: PaymentResponse) {
        TODO("Not yet implemented")
    }
}