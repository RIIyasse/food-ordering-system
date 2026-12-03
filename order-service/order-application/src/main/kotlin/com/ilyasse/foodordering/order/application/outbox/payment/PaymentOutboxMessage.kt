package com.ilyasse.foodordering.order.application.outbox.payment

import com.ilyasse.foodordering.common.domain.valueobject.OrderStatus
import com.ilyasse.foodordering.order.domain.entity.Order
import com.ilyasse.foodordering.outbox.OutboxStatus
import com.ilyasse.foodordering.saga.SagaStatus
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.util.UUID

/** One row of the payment outbox: a [PaymentRequestPayload] (pay or refund) waiting to be sent to payment-service. */
data class PaymentOutboxMessage(
    val id: UUID,
    val sagaId: UUID,
    val createdAt: ZonedDateTime,
    val type: String,
    var payload: String, // replaced by the refund request when the restaurant rejects the order
    var sagaStatus: SagaStatus,
    var orderStatus: OrderStatus,
    var outboxStatus: OutboxStatus,
    val version: Int = 0,
    var processedAt: ZonedDateTime? = null,
    // [attempts] counts the sends tried so far (see OutboxRelayProperties.maxAttempts).
    var attempts: Int = 0,
)

/** Moves the row with the saga: a saga step calls it after it changed the order. */
internal fun PaymentOutboxMessage.updatedWith(order: Order, sagaStatus: SagaStatus) = apply {
    this.sagaStatus = sagaStatus
    orderStatus = order.orderStatus
    processedAt = ZonedDateTime.now(ZoneOffset.UTC)
}
