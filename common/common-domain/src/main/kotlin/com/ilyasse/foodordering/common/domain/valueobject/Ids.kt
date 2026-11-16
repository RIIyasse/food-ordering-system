package com.ilyasse.foodordering.common.domain.valueobject

import com.ilyasse.foodordering.common.domain.ddd.Identifier
import java.util.UUID

@JvmInline value class OrderID(override val value: UUID) : Identifier<UUID> {
    companion object { fun new() = OrderID(UUID.randomUUID()) }
}

@JvmInline value class CustomerID(override val value: UUID) : Identifier<UUID> {
    companion object { fun new() = CustomerID(UUID.randomUUID()) }
}

@JvmInline value class RestaurantID(override val value: UUID) : Identifier<UUID> {
    companion object { fun new() = RestaurantID(UUID.randomUUID()) }
}