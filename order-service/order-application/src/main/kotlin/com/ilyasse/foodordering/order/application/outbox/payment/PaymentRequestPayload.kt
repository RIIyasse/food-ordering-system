package com.ilyasse.foodordering.order.application.outbox.payment

import com.fasterxml.jackson.annotation.JsonProperty
import java.math.BigDecimal
import java.time.ZonedDateTime

/** A payment request: pay the order (`paymentOrderStatus` PENDING) or refund it (CANCELLED). Stored as JSON in the payment outbox. */
data class PaymentRequestPayload(
    @JsonProperty
    var orderId: String,
    @JsonProperty
    var customerId: String,
    @JsonProperty
    var price: BigDecimal,
    @JsonProperty
    var createdAt: ZonedDateTime,
    @JsonProperty
    var paymentOrderStatus: String
)