package com.ilyasse.foodordering.order.application.port.input.usecase.dto.trackorder

import com.ilyasse.foodordering.common.domain.valueobject.OrderStatus
import jakarta.validation.constraints.NotNull
import java.util.UUID

data class TrackOrderResponse(
    @field:NotNull val orderTrackingId: UUID,
    @field:NotNull val orderStatus: OrderStatus,
    val failureMessages: MutableList<String>

) {
}