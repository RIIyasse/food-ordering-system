package com.ilyasse.foodordering.payment.adapter.messaging.mapper

import com.ilyasse.foodordering.common.domain.valueobject.PaymentOrderStatus
import com.ilyasse.foodordering.kafka.order.avro.model.PaymentRequestAvroModel
import com.ilyasse.foodordering.kafka.order.avro.model.PaymentResponseAvroModel
import com.ilyasse.foodordering.payment.application.messaging.paymentrequest.dto.PaymentRequest
import com.ilyasse.foodordering.payment.application.outbox.model.OrderEventPayload
import org.springframework.stereotype.Component
import java.util.UUID
import kotlin.time.toKotlinInstant
import com.ilyasse.foodordering.kafka.order.avro.model.PaymentStatus as AvroPaymentStatus

@Component
class PaymentMessagingDataMapper {

    fun paymentRequestAvroModelToPaymentRequest(paymentRequestAvroModel: PaymentRequestAvroModel): PaymentRequest =
        PaymentRequest(
            id = paymentRequestAvroModel.id,
            sagaId = paymentRequestAvroModel.sagaId,
            orderId = paymentRequestAvroModel.orderId,
            customerId = paymentRequestAvroModel.customerId,
            price = paymentRequestAvroModel.price,
            createdAt = paymentRequestAvroModel.createdAt.toKotlinInstant(),
            paymentOrderStatus = PaymentOrderStatus.valueOf(paymentRequestAvroModel.paymentOrderStatus.name),
        )

    fun orderEventPayloadToPaymentResponseAvroModel(sagaId: UUID, orderEventPayload: OrderEventPayload): PaymentResponseAvroModel =
        PaymentResponseAvroModel.newBuilder()
            .setId(UUID.randomUUID())
            .setSagaId(sagaId)
            .setPaymentId(orderEventPayload.paymentId)
            .setCustomerId(orderEventPayload.customerId)
            .setOrderId(orderEventPayload.orderId)
            .setPrice(orderEventPayload.price)
            .setCreatedAt(orderEventPayload.createdAt)
            .setPaymentStatus(AvroPaymentStatus.valueOf(orderEventPayload.paymentStatus.name))
            .setFailureMessages(orderEventPayload.failureMessages)
            .build()
}
