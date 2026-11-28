package com.ilyasse.foodordering.order.application.messaging.paymentresponse

import com.ilyasse.foodordering.order.application.messaging.paymentresponse.dto.PaymentResponse

interface PaymentResponseMessageListener {
    fun paymentCompleted(paymentResponse: PaymentResponse)
    fun paymentCancelled(paymentResponse: PaymentResponse)
}