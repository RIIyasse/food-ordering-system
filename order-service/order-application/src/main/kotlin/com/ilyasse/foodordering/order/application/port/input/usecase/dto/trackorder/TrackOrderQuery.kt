package com.ilyasse.foodordering.order.application.port.input.usecase.dto.trackorder

import jakarta.validation.constraints.NotNull
import java.util.UUID

data class TrackOrderQuery(@field:NotNull val orderTrackingId: UUID) {
}