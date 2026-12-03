package com.ilyasse.foodordering.customer.adapter.persistence.outbox.mapper

import com.ilyasse.foodordering.customer.adapter.persistence.outbox.entity.CustomerOutboxEntity
import com.ilyasse.foodordering.customer.application.outbox.CustomerOutboxMessage
import org.springframework.stereotype.Component
import kotlin.time.toJavaInstant
import kotlin.time.toKotlinInstant

@Component
class CustomerOutboxDataAccessMapper {

    fun toEntity(message: CustomerOutboxMessage): CustomerOutboxEntity = CustomerOutboxEntity(
        id = message.id,
        createdAt = message.createdAt.toJavaInstant(),
        processedAt = message.processedAt?.toJavaInstant(),
        payload = message.payload,
        outboxStatus = message.outboxStatus,
        attempts = message.attempts,
        version = message.version,
    )

    fun toMessage(entity: CustomerOutboxEntity): CustomerOutboxMessage = CustomerOutboxMessage(
        id = entity.id,
        createdAt = entity.createdAt.toKotlinInstant(),
        processedAt = entity.processedAt?.toKotlinInstant(),
        payload = entity.payload,
        outboxStatus = entity.outboxStatus,
        attempts = entity.attempts,
        version = entity.version,
    )
}
