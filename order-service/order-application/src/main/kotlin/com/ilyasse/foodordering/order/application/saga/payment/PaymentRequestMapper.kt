package com.ilyasse.foodordering.order.application.saga.payment

import com.ilyasse.foodordering.common.domain.valueobject.PaymentOrderStatus
import com.ilyasse.foodordering.order.domain.Order
import com.ilyasse.foodordering.order.domain.OrderCancellingEvent
import com.ilyasse.foodordering.order.domain.OrderCreatedEvent
import java.time.ZoneOffset
import kotlin.time.Instant
import kotlin.time.toJavaInstant

// Domain event -> payment request: the event says what happened to the order, the request says what we ask
// payment-service to do about it.

/** The order was created: ask payment-service to take its price. */
internal fun OrderCreatedEvent.toPaymentRequest(): PaymentRequestPayload =
    order.toPaymentRequestPayload(occuredAt, PaymentOrderStatus.PENDING)

/** The restaurant rejected the paid order: ask payment-service to give its price back. */
internal fun OrderCancellingEvent.toRefundRequest(): PaymentRequestPayload =
    order.toPaymentRequestPayload(occuredAt, PaymentOrderStatus.CANCELLED)

private fun Order.toPaymentRequestPayload(occurredAt: Instant, status: PaymentOrderStatus) = PaymentRequestPayload(
    orderId = id.value.toString(),
    customerId = customerId.value.toString(),
    price = price.amount,
    createdAt = occurredAt.toJavaInstant().atZone(ZoneOffset.UTC),
    paymentOrderStatus = status.name
)
