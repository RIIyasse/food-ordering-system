package com.ilyasse.foodordering.order.application.service.dto.track

import jakarta.validation.constraints.NotNull
import java.util.UUID

data class TrackOrderQuery(@field:NotNull val orderTrackingID: UUID) {
}