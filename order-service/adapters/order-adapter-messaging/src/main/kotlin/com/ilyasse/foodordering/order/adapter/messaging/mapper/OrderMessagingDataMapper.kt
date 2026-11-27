package com.ilyasse.foodordering.order.adapter.messaging.mapper

import com.ilyasse.foodordering.kafka.order.avro.model.PaymentOrderStatus
import com.ilyasse.foodordering.kafka.order.avro.model.PaymentRequestAvroModel
import com.ilyasse.foodordering.kafka.order.avro.model.PaymentResponseAvroModel
import com.ilyasse.foodordering.kafka.order.avro.model.RestaurantApprovalRequestAvroModel
import com.ilyasse.foodordering.kafka.order.avro.model.RestaurantApprovalResponseAvroModel
import com.ilyasse.foodordering.kafka.order.avro.model.RestaurantOrderStatus
import com.ilyasse.foodordering.order.application.port.input.messaging.dto.PaymentResponse
import com.ilyasse.foodordering.order.application.port.input.messaging.dto.RestaurantApprovalResponse
import com.ilyasse.foodordering.order.domain.entity.Order
import com.ilyasse.foodordering.order.domain.event.OrderCancelledEvent
import com.ilyasse.foodordering.order.domain.event.OrderCreatedEvent
import com.ilyasse.foodordering.order.domain.event.OrderPaidEvent
import com.ilyasse.foodordering.common.domain.valueobject.OrderApprovalStatus
import com.ilyasse.foodordering.common.domain.valueobject.PaymentStatus
import org.springframework.stereotype.Component
import java.util.UUID
import kotlin.time.Instant
import kotlin.time.toJavaInstant
import kotlin.time.toKotlinInstant

@Component
class OrderMessagingDataMapper {

    fun orderCreatedEventToPaymentRequestAvroModel(orderCreatedEvent: com.ilyasse.foodordering.order.domain.event.OrderCreatedEvent): PaymentRequestAvroModel =
        paymentRequest(orderCreatedEvent.order, orderCreatedEvent.occuredAt, PaymentOrderStatus.PENDING)

    fun orderCancelledEventToPaymentRequestAvroModel(orderCancelledEvent: com.ilyasse.foodordering.order.domain.event.OrderCancelledEvent): PaymentRequestAvroModel =
        paymentRequest(orderCancelledEvent.order, orderCancelledEvent.occuredAt, PaymentOrderStatus.CANCELLED)

    private fun paymentRequest(order: com.ilyasse.foodordering.order.domain.entity.Order, occurredAt: Instant, status: PaymentOrderStatus): PaymentRequestAvroModel =
        PaymentRequestAvroModel.newBuilder()
            .setId(UUID.randomUUID())
            .setSagaId(order.id.value)
            .setCustomerId(order.customerId.value)
            .setOrderId(order.id.value)
            .setPrice(order.price.amount)
            .setCreatedAt(occurredAt.toJavaInstant())
            .setPaymentOrderStatus(status)
            .build()

    fun orderPaidEventToRestaurantApprovalRequestAvroModel(orderPaidEvent: com.ilyasse.foodordering.order.domain.event.OrderPaidEvent): RestaurantApprovalRequestAvroModel {

        val products: List<com.ilyasse.foodordering.kafka.order.avro.model.Product> =
            orderPaidEvent.order.orderItems.stream()
                .map { item ->
                    com.ilyasse.foodordering.kafka.order.avro.model.Product.newBuilder().setId(item.product.id.value.toString())
                        .setQuantity(item.quantity).build()
                }
                .toList()

        return RestaurantApprovalRequestAvroModel.newBuilder()
            .setId(UUID.randomUUID())
            .setOrderId(orderPaidEvent.aggregateId.value)
            .setRestaurantId(orderPaidEvent.order.restaurantId.value)
            .setProducts(products)
            .setPrice(orderPaidEvent.order.price.amount)
            .setCreatedAt(orderPaidEvent.occuredAt.toJavaInstant())
            .setRestaurantOrderStatus(RestaurantOrderStatus.PAID)
            .build()
    }

    fun paymentResponseAvroModelToPaymentResponse(paymentResponseAvroModel: PaymentResponseAvroModel): PaymentResponse =
        PaymentResponse(
            id = paymentResponseAvroModel.id.toString(),
            sagaId = paymentResponseAvroModel.sagaId.toString(),
            orderId = paymentResponseAvroModel.orderId.toString(),
            paymentId = paymentResponseAvroModel.paymentId.toString(),
            customerId = paymentResponseAvroModel.customerId.toString(),
            price = paymentResponseAvroModel.price,
            createdAt = paymentResponseAvroModel.createdAt.toKotlinInstant(),
            paymentStatus = PaymentStatus.valueOf(paymentResponseAvroModel.paymentStatus.name),
            failureMessages = paymentResponseAvroModel.failureMessages.toMutableList(),
        )

    fun restaurantResponseAvroModelToRestaurantResponse(restaurantApprovalResponseAvroModel: RestaurantApprovalResponseAvroModel): RestaurantApprovalResponse =
        RestaurantApprovalResponse(
            id = restaurantApprovalResponseAvroModel.id.toString(),
            sagaId = restaurantApprovalResponseAvroModel.sagaId.toString(),
            orderId = restaurantApprovalResponseAvroModel.orderId.toString(),
            restaurantId = restaurantApprovalResponseAvroModel.restaurantId.toString(),
            createdAt = restaurantApprovalResponseAvroModel.createdAt.toKotlinInstant(),
            orderApprovalStatus = OrderApprovalStatus.valueOf(restaurantApprovalResponseAvroModel.orderApprovalStatus.name),
            failureMessages = restaurantApprovalResponseAvroModel.failureMessages.toMutableList(),
        )
}
