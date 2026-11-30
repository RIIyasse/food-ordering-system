package com.ilyasse.foodordering.restaurant.adapter.messaging.mapper

import com.ilyasse.foodordering.common.domain.valueobject.RestaurantOrderStatus
import com.ilyasse.foodordering.kafka.order.avro.model.OrderApprovalStatus
import com.ilyasse.foodordering.kafka.order.avro.model.RestaurantApprovalRequestAvroModel
import com.ilyasse.foodordering.kafka.order.avro.model.RestaurantApprovalResponseAvroModel
import com.ilyasse.foodordering.restaurant.application.outbox.order.RestaurantApprovalResponsePayload
import com.ilyasse.foodordering.restaurant.application.usecase.restaurantapproval.dto.ProductDTO
import com.ilyasse.foodordering.restaurant.application.usecase.restaurantapproval.dto.RestaurantApprovalRequest
import java.util.UUID
import kotlin.time.toKotlinInstant

// The one boundary between the application's requests and responses and their Avro wire format.
// The saga id comes from the request and goes back with the response: order-service finds its saga with it.

fun RestaurantApprovalRequestAvroModel.toRestaurantApprovalRequest(): RestaurantApprovalRequest =
    RestaurantApprovalRequest(
        id = id,
        sagaId = sagaId,
        restaurantId = restaurantId,
        orderId = orderId,
        restaurantOrderStatus = RestaurantOrderStatus.valueOf(restaurantOrderStatus.name),
        // The Avro product id is a plain string (no uuid logical type in the schema).
        products = products.map { ProductDTO(UUID.fromString(it.id), it.quantity) },
        price = price,
        createdAt = createdAt.toKotlinInstant(),
    )

fun RestaurantApprovalResponsePayload.toAvro(sagaId: UUID): RestaurantApprovalResponseAvroModel =
    RestaurantApprovalResponseAvroModel.newBuilder()
        .setId(UUID.randomUUID())
        .setSagaId(sagaId)
        .setOrderId(orderId)
        .setRestaurantId(restaurantId)
        .setCreatedAt(createdAt)
        .setOrderApprovalStatus(OrderApprovalStatus.valueOf(orderApprovalStatus.name))
        .setFailureMessages(failureMessages)
        .build()
