package com.ilyasse.foodordering.order.application.outbox.payment

import java.math.BigDecimal
import java.time.ZonedDateTime

/** A payment request: pay the order (`paymentOrderStatus` PENDING) or refund it (CANCELLED). Written to `outbox_event` as Avro. */
data class PaymentRequestPayload(
    var orderId: String,
    var customerId: String,
    var price: BigDecimal,
    var createdAt: ZonedDateTime,
    var paymentOrderStatus: String
)