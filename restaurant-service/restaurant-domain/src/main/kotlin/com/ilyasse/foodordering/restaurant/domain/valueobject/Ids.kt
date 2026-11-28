package com.ilyasse.foodordering.restaurant.domain.valueobject

import com.ilyasse.foodordering.common.domain.ddd.Identifier
import java.util.UUID

@JvmInline value class OrderApprovalId(override val value: UUID) : Identifier<UUID> {
    companion object { fun new() = OrderApprovalId(UUID.randomUUID()) }
}

@JvmInline value class ProductId(override val value: UUID) : Identifier<UUID>
