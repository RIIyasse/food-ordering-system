package com.ilyasse.foodordering.order.application.port.input.usecase

import com.ilyasse.foodordering.order.application.port.input.usecase.dto.trackorder.TrackOrderQuery
import com.ilyasse.foodordering.order.application.port.input.usecase.dto.trackorder.TrackOrderResponse
import jakarta.validation.Valid

/** Input port: returns the current status of an order from its tracking id. */
interface TrackOrderUseCase {
    fun trackOrder(@Valid trackOrderQuery: TrackOrderQuery): TrackOrderResponse
}
