package com.ilyasse.foodordering.order.application.query.trackorder

import jakarta.validation.Valid

/** Input port: returns the current status of an order from its tracking id. */
interface TrackOrderUseCase {
    fun trackOrder(@Valid trackOrderQuery: TrackOrderQuery): TrackOrderResponse
}
