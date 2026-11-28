package com.ilyasse.foodordering.order.application.usecase.trackorder

import com.ilyasse.foodordering.order.application.usecase.trackorder.dto.TrackOrderQuery
import com.ilyasse.foodordering.order.application.usecase.trackorder.dto.TrackOrderResponse
import jakarta.validation.Valid

/** Input port: returns the current status of an order from its tracking id. */
interface TrackOrderUseCase {
    fun trackOrder(@Valid trackOrderQuery: TrackOrderQuery): TrackOrderResponse
}
