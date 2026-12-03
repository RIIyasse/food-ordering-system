package com.ilyasse.foodordering.order.adapter.persistence.outbox.payment.mapper

import com.ilyasse.foodordering.order.adapter.persistence.outbox.payment.entity.PaymentOutboxEntity
import com.ilyasse.foodordering.order.application.outbox.payment.PaymentOutboxMessage
import org.springframework.stereotype.Component

@Component
class PaymentOutboxDataAccessMapper {

    fun toEntity(message: PaymentOutboxMessage): PaymentOutboxEntity = PaymentOutboxEntity(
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

    fun toMessage(entity: PaymentOutboxEntity): PaymentOutboxMessage = PaymentOutboxMessage(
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
