package com.ilyasse.foodordering.order.application.service.ports.input.message.listener.payment

import com.ilyasse.foodordering.order.application.service.dto.message.PaymentResponse

interface PaymentResponseMessageListener {
    fun paymentCompleted(paymentResponse: PaymentResponse)
    fun paymentCancelled(paymentResponse: PaymentResponse)
}