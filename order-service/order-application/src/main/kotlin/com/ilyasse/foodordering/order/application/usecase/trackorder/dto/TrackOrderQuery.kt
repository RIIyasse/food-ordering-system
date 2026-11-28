package com.ilyasse.foodordering.order.application.usecase.trackorder.dto

import jakarta.validation.constraints.NotNull
import java.util.UUID

data class TrackOrderQuery(@field:NotNull val orderTrackingId: UUID) {
}