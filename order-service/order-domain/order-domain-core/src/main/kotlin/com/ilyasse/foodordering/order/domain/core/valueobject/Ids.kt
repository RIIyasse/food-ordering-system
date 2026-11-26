package com.ilyasse.foodordering.order.domain.core.valueobject

import com.ilyasse.foodordering.common.domain.ddd.Identifier
import java.util.UUID


@JvmInline value class OrderItemId (override val value: Long) : Identifier<Long>
@JvmInline value class ProductId (override val value: UUID) : Identifier<UUID>
@JvmInline value class TrackingId (override val value: UUID) : Identifier<UUID> {
    companion object { fun new() = TrackingId(UUID.randomUUID()) }
}