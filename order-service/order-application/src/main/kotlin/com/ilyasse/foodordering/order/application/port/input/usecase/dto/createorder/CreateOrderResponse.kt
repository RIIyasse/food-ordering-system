package com.ilyasse.foodordering.order.application.port.input.usecase.dto.createorder

import com.ilyasse.foodordering.common.domain.valueobject.OrderStatus
import jakarta.validation.constraints.NotNull
import java.util.UUID

data class CreateOrderResponse(
    @field:NotNull val orderTrackingId: UUID,
    @field:NotNull val orderStatus: OrderStatus,
    @field:NotNull val message: String
) {
}