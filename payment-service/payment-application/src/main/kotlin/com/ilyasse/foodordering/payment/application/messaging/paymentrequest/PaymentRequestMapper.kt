package com.ilyasse.foodordering.payment.application.messaging.paymentrequest

import com.ilyasse.foodordering.common.domain.valueobject.CustomerId
import com.ilyasse.foodordering.common.domain.valueobject.Money
import com.ilyasse.foodordering.common.domain.valueobject.OrderId
import com.ilyasse.foodordering.payment.application.messaging.paymentrequest.dto.PaymentRequest
import com.ilyasse.foodordering.payment.application.outbox.model.OrderEventPayload
import com.ilyasse.foodordering.payment.domain.entity.Payment
import com.ilyasse.foodordering.payment.domain.event.PaymentEvent
import kotlin.time.toJavaInstant

/** A new payment for the requested order: it generates its own id and creation time. */
internal fun PaymentRequest.toDomain(): Payment = Payment(
    orderId = OrderId(orderId),
    customerId = CustomerId(customerId),
    price = Money(price),
)

internal fun PaymentEvent.toOrderEventPayload(): OrderEventPayload = OrderEventPayload(
    paymentId = payment.id.value,
    customerId = payment.customerId.value,
    orderId = payment.orderId.value,
    price = payment.price.amount,
    createdAt = occuredAt.toJavaInstant(),
    paymentStatus = checkNotNull(payment.paymentStatus) { "Payment ${payment.id.value} has no status" },
    failureMessages = failureMessages,
)
