package com.ilyasse.foodordering.order.domain.core.valueobject

import com.ilyasse.foodordering.common.domain.ddd.Identifier
import java.util.UUID


@JvmInline value class OrderItemID (override val value: Long) : Identifier<Long>
@JvmInline value class ProductID (override val value: UUID) : Identifier<UUID>
@JvmInline value class TrackingID (override val value: UUID) : Identifier<UUID> {
    companion object { fun new() = TrackingID(UUID.randomUUID()) }
}