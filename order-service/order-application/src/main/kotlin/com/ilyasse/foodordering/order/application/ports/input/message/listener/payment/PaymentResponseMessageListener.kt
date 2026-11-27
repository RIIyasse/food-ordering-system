package com.ilyasse.foodordering.order.application.ports.input.message.listener.payment

import com.ilyasse.foodordering.order.application.dto.message.PaymentResponse

interface PaymentResponseMessageListener {
    fun paymentCompleted(paymentResponse: PaymentResponse)
    fun paymentCancelled(paymentResponse: PaymentResponse)
}