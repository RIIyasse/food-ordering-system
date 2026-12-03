package com.ilyasse.foodordering.order.adapter.messaging.mapper

import com.ilyasse.foodordering.common.domain.valueobject.OrderApprovalStatus
import com.ilyasse.foodordering.common.domain.valueobject.PaymentStatus
import com.ilyasse.foodordering.kafka.order.avro.model.CustomerAvroModel
import com.ilyasse.foodordering.kafka.order.avro.model.PaymentOrderStatus
import com.ilyasse.foodordering.kafka.order.avro.model.PaymentRequestAvroModel
import com.ilyasse.foodordering.kafka.order.avro.model.PaymentResponseAvroModel
import com.ilyasse.foodordering.kafka.order.avro.model.Product
import com.ilyasse.foodordering.kafka.order.avro.model.RestaurantApprovalRequestAvroModel
import com.ilyasse.foodordering.kafka.order.avro.model.RestaurantApprovalResponseAvroModel
import com.ilyasse.foodordering.kafka.order.avro.model.RestaurantOrderStatus
import com.ilyasse.foodordering.order.application.outbox.payment.PaymentRequestPayload
import com.ilyasse.foodordering.order.application.outbox.restaurantapproval.RestaurantApprovalRequestPayload
import com.ilyasse.foodordering.order.application.saga.payment.dto.PaymentResponse
import com.ilyasse.foodordering.order.application.saga.restaurantapproval.dto.RestaurantApprovalResponse
import com.ilyasse.foodordering.order.application.usecase.synccustomer.dto.CustomerSnapshot
import java.util.UUID
import kotlin.time.toKotlinInstant

// The one boundary between the application's requests and responses and their Avro wire format.
// The saga id comes from the outbox row: payment-service and restaurant-service send it back in their answers.

fun PaymentRequestPayload.toAvro(sagaId: UUID): PaymentRequestAvroModel =
    PaymentRequestAvroModel.newBuilder()
        .setId(UUID.randomUUID())
        .setSagaId(sagaId)
        .setCustomerId(UUID.fromString(customerId))
        .setOrderId(UUID.fromString(orderId))
        .setPrice(price)
        .setCreatedAt(createdAt.toInstant())
        .setPaymentOrderStatus(PaymentOrderStatus.valueOf(paymentOrderStatus))
        .build()

fun RestaurantApprovalRequestPayload.toAvro(sagaId: UUID): RestaurantApprovalRequestAvroModel =
    RestaurantApprovalRequestAvroModel.newBuilder()
        .setId(UUID.randomUUID())
        .setSagaId(sagaId)
        .setOrderId(UUID.fromString(orderId))
        .setRestaurantId(UUID.fromString(restaurantId))
        .setProducts(products.map { Product.newBuilder().setId(it.id).setQuantity(it.quantity).build() })
        .setPrice(price)
        .setCreatedAt(createdAt.toInstant())
        .setRestaurantOrderStatus(RestaurantOrderStatus.valueOf(restaurantOrderStatus))
        .build()

fun PaymentResponseAvroModel.toPaymentResponse(): PaymentResponse =
    PaymentResponse(
        id = id.toString(),
        sagaId = sagaId.toString(),
        orderId = orderId.toString(),
        paymentId = paymentId.toString(),
        customerId = customerId.toString(),
        price = price,
        createdAt = createdAt.toKotlinInstant(),
        paymentStatus = PaymentStatus.valueOf(paymentStatus.name),
        failureMessages = failureMessages.toMutableList(),
    )

fun RestaurantApprovalResponseAvroModel.toRestaurantApprovalResponse(): RestaurantApprovalResponse =
    RestaurantApprovalResponse(
        id = id.toString(),
        sagaId = sagaId.toString(),
        orderId = orderId.toString(),
        restaurantId = restaurantId.toString(),
        createdAt = createdAt.toKotlinInstant(),
        orderApprovalStatus = OrderApprovalStatus.valueOf(orderApprovalStatus.name),
        failureMessages = failureMessages.toMutableList(),
    )

fun CustomerAvroModel.toCustomerSnapshot(): CustomerSnapshot =
    CustomerSnapshot(
        customerId = id,
        username = username,
        firstName = firstName,
        lastName = lastName,
        version = version,
    )
