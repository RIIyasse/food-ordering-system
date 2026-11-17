package com.ilyasse.foodordering.order.application.service.ports.input.service

import com.ilyasse.foodordering.order.application.service.dto.create.CreateOrderCommand
import com.ilyasse.foodordering.order.application.service.dto.create.CreateOrderResponse
import com.ilyasse.foodordering.order.application.service.dto.track.TrackOrderQuery
import com.ilyasse.foodordering.order.application.service.dto.track.TrackOrderResponse
import jakarta.validation.Valid

interface OrderApplicationService {
    fun createOrder(@Valid createOrderCommand: CreateOrderCommand) : CreateOrderResponse
    fun trackOrder(@Valid trackOrderQuery: TrackOrderQuery) : TrackOrderResponse
}