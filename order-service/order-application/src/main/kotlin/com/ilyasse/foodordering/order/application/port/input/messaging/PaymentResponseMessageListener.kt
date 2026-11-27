package com.ilyasse.foodordering.order.application.port.input.messaging

import com.ilyasse.foodordering.order.application.port.input.messaging.dto.PaymentResponse

interface PaymentResponseMessageListener {
    fun paymentCompleted(paymentResponse: PaymentResponse)
    fun paymentCancelled(paymentResponse: PaymentResponse)
}