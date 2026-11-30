package com.ilyasse.foodordering.payment.application.outbox.order

import com.ilyasse.foodordering.payment.domain.event.PaymentEvent
import kotlin.time.toJavaInstant

// Domain event -> payment response: the event says what happened to the payment, the response tells
// order-service about it.

/** The payment was completed, failed or cancelled: answer order-service with its new status. */
internal fun PaymentEvent.toPaymentResponse(): PaymentResponsePayload = PaymentResponsePayload(
    paymentId = payment.id.value,
    customerId = payment.customerId.value,
    orderId = payment.orderId.value,
    price = payment.price.amount,
    createdAt = occuredAt.toJavaInstant(),
    paymentStatus = checkNotNull(payment.paymentStatus) { "Payment ${payment.id.value} has no status" },
    failureMessages = failureMessages,
)
