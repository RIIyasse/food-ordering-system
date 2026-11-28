package com.ilyasse.foodordering.restaurant.adapter.messaging.mapper

import com.ilyasse.foodordering.common.domain.valueobject.RestaurantOrderStatus
import com.ilyasse.foodordering.kafka.order.avro.model.RestaurantApprovalRequestAvroModel
import com.ilyasse.foodordering.kafka.order.avro.model.RestaurantApprovalResponseAvroModel
import com.ilyasse.foodordering.restaurant.application.messaging.restaurantapproval.dto.ProductDTO
import com.ilyasse.foodordering.restaurant.application.messaging.restaurantapproval.dto.RestaurantApprovalRequest
import com.ilyasse.foodordering.restaurant.application.outbox.model.OrderEventPayload
import org.springframework.stereotype.Component
import java.util.UUID
import kotlin.time.toKotlinInstant
import com.ilyasse.foodordering.kafka.order.avro.model.OrderApprovalStatus as AvroOrderApprovalStatus

@Component
class RestaurantMessagingDataMapper {

    fun restaurantApprovalRequestAvroModelToRestaurantApproval(
        restaurantApprovalRequestAvroModel: RestaurantApprovalRequestAvroModel,
    ): RestaurantApprovalRequest = RestaurantApprovalRequest(
        id = restaurantApprovalRequestAvroModel.id,
        sagaId = restaurantApprovalRequestAvroModel.sagaId,
        restaurantId = restaurantApprovalRequestAvroModel.restaurantId,
        orderId = restaurantApprovalRequestAvroModel.orderId,
        restaurantOrderStatus = RestaurantOrderStatus.valueOf(restaurantApprovalRequestAvroModel.restaurantOrderStatus.name),
        // The Avro product id is a plain string (no uuid logical type in the schema).
        products = restaurantApprovalRequestAvroModel.products.map { ProductDTO(UUID.fromString(it.id), it.quantity) },
        price = restaurantApprovalRequestAvroModel.price,
        createdAt = restaurantApprovalRequestAvroModel.createdAt.toKotlinInstant(),
    )

    fun orderEventPayloadToRestaurantApprovalResponseAvroModel(
        sagaId: UUID,
        orderEventPayload: OrderEventPayload,
    ): RestaurantApprovalResponseAvroModel =
        RestaurantApprovalResponseAvroModel.newBuilder()
            .setId(UUID.randomUUID())
            .setSagaId(sagaId)
            .setOrderId(orderEventPayload.orderId)
            .setRestaurantId(orderEventPayload.restaurantId)
            .setCreatedAt(orderEventPayload.createdAt)
            .setOrderApprovalStatus(AvroOrderApprovalStatus.valueOf(orderEventPayload.orderApprovalStatus.name))
            .setFailureMessages(orderEventPayload.failureMessages)
            .build()
}
