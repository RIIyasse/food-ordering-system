package com.ilyasse.foodordering.order.application.port.input.usecase.dto.createorder

import jakarta.validation.constraints.NotNull
import java.math.BigDecimal
import java.util.UUID

data class OrderItemDTO(
    @field:NotNull val productId: UUID,
    @field:NotNull val quantity: Int,
    @field:NotNull val price: BigDecimal,
    @field:NotNull val subTotal: BigDecimal
) {
}