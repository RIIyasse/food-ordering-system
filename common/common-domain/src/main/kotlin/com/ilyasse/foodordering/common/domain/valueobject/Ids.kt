package com.ilyasse.foodordering.common.domain.valueobject

import com.ilyasse.foodordering.common.domain.ddd.Identifier
import java.util.UUID

@JvmInline value class OrderId(override val value: UUID) : Identifier<UUID> {
    companion object { fun new() = OrderId(UUID.randomUUID()) }
}

@JvmInline value class CustomerId(override val value: UUID) : Identifier<UUID> {
    companion object { fun new() = CustomerId(UUID.randomUUID()) }
}

@JvmInline value class RestaurantId(override val value: UUID) : Identifier<UUID> {
    companion object { fun new() = RestaurantId(UUID.randomUUID()) }
}