package com.ilyasse.foodordering.payment.application.messaging.paymentrequest.dto

import com.ilyasse.foodordering.common.domain.valueobject.PaymentOrderStatus
import java.math.BigDecimal
import java.util.UUID
import kotlin.time.Instant

/** A payment request from the order service: pay the order (PENDING) or give the money back (CANCELLED). */
data class PaymentRequest(
    val id: UUID,
    val sagaId: UUID,
    val orderId: UUID,
    val customerId: UUID,
    val price: BigDecimal,
    val createdAt: Instant,
    val paymentOrderStatus: PaymentOrderStatus,
)
