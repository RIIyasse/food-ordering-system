package com.ilyasse.foodordering.restaurant.adapter.persistence.outbox.order.mapper

import com.ilyasse.foodordering.restaurant.adapter.persistence.outbox.order.entity.OrderOutboxEntity
import com.ilyasse.foodordering.restaurant.application.outbox.order.OrderOutboxMessage
import org.springframework.stereotype.Component
import kotlin.time.toJavaInstant
import kotlin.time.toKotlinInstant

@Component
class OrderOutboxDataAccessMapper {

    fun toEntity(message: OrderOutboxMessage): OrderOutboxEntity = OrderOutboxEntity(
        id = message.id,
        sagaId = message.sagaId,
        createdAt = message.createdAt.toJavaInstant(),
        processedAt = message.processedAt?.toJavaInstant(),
        type = message.type,
        payload = message.payload,
        outboxStatus = message.outboxStatus,
        approvalStatus = message.approvalStatus,
        attempts = message.attempts,
        version = message.version,
    )

    fun toMessage(entity: OrderOutboxEntity): OrderOutboxMessage = OrderOutboxMessage(
        id = entity.id,
        sagaId = entity.sagaId,
        createdAt = entity.createdAt.toKotlinInstant(),
        processedAt = entity.processedAt?.toKotlinInstant(),
        type = entity.type,
        payload = entity.payload,
        outboxStatus = entity.outboxStatus,
        approvalStatus = entity.approvalStatus,
        attempts = entity.attempts,
        version = entity.version,
    )
}
