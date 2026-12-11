package com.ilyasse.foodordering.order.application.query.trackorder

import jakarta.validation.constraints.NotNull
import java.util.UUID

data class TrackOrderQuery(@field:NotNull val orderTrackingId: UUID) {
}