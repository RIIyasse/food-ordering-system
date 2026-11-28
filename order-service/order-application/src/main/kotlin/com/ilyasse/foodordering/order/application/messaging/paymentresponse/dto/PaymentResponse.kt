package com.ilyasse.foodordering.order.application.messaging.paymentresponse.dto

import com.ilyasse.foodordering.common.domain.valueobject.PaymentStatus
import java.math.BigDecimal
import kotlin.time.Instant

data class PaymentResponse(
    val id: String,
    val sagaId: String,
    val orderId: String,
    val paymentId: String,
    val customerId: String,
    val price: BigDecimal,
    val createdAt: Instant,
    val paymentStatus: PaymentStatus,
    val failureMessages: MutableList<String>
) {
}