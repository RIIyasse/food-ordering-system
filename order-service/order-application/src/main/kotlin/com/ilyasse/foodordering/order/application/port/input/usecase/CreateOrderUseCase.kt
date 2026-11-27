package com.ilyasse.foodordering.order.application.port.input.usecase

import com.ilyasse.foodordering.order.application.port.input.usecase.dto.createorder.CreateOrderCommand
import com.ilyasse.foodordering.order.application.port.input.usecase.dto.createorder.CreateOrderResponse
import jakarta.validation.Valid

/** Input port: places a new order, validates it against the domain and requests its payment. */
interface CreateOrderUseCase {
    fun createOrder(@Valid createOrderCommand: CreateOrderCommand): CreateOrderResponse
}
