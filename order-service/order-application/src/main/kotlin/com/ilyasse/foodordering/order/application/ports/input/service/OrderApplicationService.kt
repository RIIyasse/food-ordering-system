package com.ilyasse.foodordering.order.application.ports.input.service

import com.ilyasse.foodordering.order.application.dto.create.CreateOrderCommand
import com.ilyasse.foodordering.order.application.dto.create.CreateOrderResponse
import com.ilyasse.foodordering.order.application.dto.track.TrackOrderQuery
import com.ilyasse.foodordering.order.application.dto.track.TrackOrderResponse
import jakarta.validation.Valid

interface OrderApplicationService {
    fun createOrder(@Valid createOrderCommand: CreateOrderCommand) : CreateOrderResponse
    fun trackOrder(@Valid trackOrderQuery: TrackOrderQuery) : TrackOrderResponse
}