package com.ilyasse.foodordering.payment.application.outbox.model

import com.ilyasse.foodordering.common.domain.valueobject.PaymentStatus
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

/**
 * The payment response for the order service, as stored in the outbox table (a JSON column).
 * [createdAt] is a java.time.Instant, not kotlin.time.Instant: Jackson reads and writes java.time types natively.
 */
data class OrderEventPayload(
    val paymentId: UUID,
    val customerId: UUID,
    val orderId: UUID,
    val price: BigDecimal,
    val createdAt: Instant,
    val paymentStatus: PaymentStatus,
    val failureMessages: List<String> = emptyList(),
)
