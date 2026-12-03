package com.ilyasse.foodordering.order.adapter.persistence.outbox.restaurantapproval.mapper

import com.ilyasse.foodordering.order.adapter.persistence.outbox.restaurantapproval.entity.RestaurantApprovalOutboxEntity
import com.ilyasse.foodordering.order.application.outbox.restaurantapproval.RestaurantApprovalOutboxMessage
import org.springframework.stereotype.Component

@Component
class RestaurantApprovalOutboxDataAccessMapper {

    fun toEntity(message: RestaurantApprovalOutboxMessage): RestaurantApprovalOutboxEntity = RestaurantApprovalOutboxEntity(
        id = message.id,
        sagaId = message.sagaId,
        createdAt = message.createdAt,
        processedAt = message.processedAt,
        type = message.type,
        payload = message.payload,
        sagaStatus = message.sagaStatus,
        orderStatus = message.orderStatus,
        outboxStatus = message.outboxStatus,
        attempts = message.attempts,
        version = message.version,
    )

    fun toMessage(entity: RestaurantApprovalOutboxEntity): RestaurantApprovalOutboxMessage = RestaurantApprovalOutboxMessage(
        id = entity.id,
        sagaId = entity.sagaId,
        createdAt = entity.createdAt,
        processedAt = entity.processedAt,
        type = entity.type,
        payload = entity.payload,
        sagaStatus = entity.sagaStatus,
        orderStatus = entity.orderStatus,
        outboxStatus = entity.outboxStatus,
        attempts = entity.attempts,
        version = entity.version,
    )
}
