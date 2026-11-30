package com.ilyasse.foodordering.payment.adapter.messaging.mapper

import com.ilyasse.foodordering.common.domain.valueobject.PaymentOrderStatus
import com.ilyasse.foodordering.kafka.order.avro.model.PaymentRequestAvroModel
import com.ilyasse.foodordering.kafka.order.avro.model.PaymentResponseAvroModel
import com.ilyasse.foodordering.kafka.order.avro.model.PaymentStatus
import com.ilyasse.foodordering.payment.application.outbox.order.PaymentResponsePayload
import com.ilyasse.foodordering.payment.application.usecase.paymentrequest.dto.PaymentRequest
import java.util.UUID
import kotlin.time.toKotlinInstant

// The one boundary between the application's requests and responses and their Avro wire format.
// The saga id comes from the request and goes back with the response: order-service finds its saga with it.

fun PaymentRequestAvroModel.toPaymentRequest(): PaymentRequest =
    PaymentRequest(
        id = id,
        sagaId = sagaId,
        orderId = orderId,
        customerId = customerId,
        price = price,
        createdAt = createdAt.toKotlinInstant(),
        paymentOrderStatus = PaymentOrderStatus.valueOf(paymentOrderStatus.name),
    )

fun PaymentResponsePayload.toAvro(sagaId: UUID): PaymentResponseAvroModel =
    PaymentResponseAvroModel.newBuilder()
        .setId(UUID.randomUUID())
        .setSagaId(sagaId)
        .setPaymentId(paymentId)
        .setCustomerId(customerId)
        .setOrderId(orderId)
        .setPrice(price)
        .setCreatedAt(createdAt)
        .setPaymentStatus(PaymentStatus.valueOf(paymentStatus.name))
        .setFailureMessages(failureMessages)
        .build()
