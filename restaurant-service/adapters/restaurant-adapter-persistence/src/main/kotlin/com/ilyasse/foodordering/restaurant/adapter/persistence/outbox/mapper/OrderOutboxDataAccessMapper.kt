package com.ilyasse.foodordering.restaurant.adapter.persistence.outbox.mapper

import com.ilyasse.foodordering.restaurant.adapter.persistence.outbox.entity.OrderOutboxEntity
import com.ilyasse.foodordering.restaurant.application.outbox.model.OrderOutboxMessage
import org.springframework.stereotype.Component
import kotlin.time.toJavaInstant
import kotlin.time.toKotlinInstant

@Component
class OrderOutboxDataAccessMapper {

    fun orderOutboxMessageToOutboxEntity(orderOutboxMessage: OrderOutboxMessage): OrderOutboxEntity = OrderOutboxEntity(
        id = orderOutboxMessage.id,
        sagaId = orderOutboxMessage.sagaId,
        createdAt = orderOutboxMessage.createdAt.toJavaInstant(),
        processedAt = orderOutboxMessage.processedAt?.toJavaInstant(),
        type = orderOutboxMessage.type,
        payload = orderOutboxMessage.payload,
        outboxStatus = orderOutboxMessage.outboxStatus,
        approvalStatus = orderOutboxMessage.approvalStatus,
        version = orderOutboxMessage.version,
    )

    fun orderOutboxEntityToOrderOutboxMessage(orderOutboxEntity: OrderOutboxEntity): OrderOutboxMessage = OrderOutboxMessage(
        id = orderOutboxEntity.id,
        sagaId = orderOutboxEntity.sagaId,
        createdAt = orderOutboxEntity.createdAt.toKotlinInstant(),
        processedAt = orderOutboxEntity.processedAt?.toKotlinInstant(),
        type = orderOutboxEntity.type,
        payload = orderOutboxEntity.payload,
        outboxStatus = orderOutboxEntity.outboxStatus,
        approvalStatus = orderOutboxEntity.approvalStatus,
        version = orderOutboxEntity.version,
    )
}
