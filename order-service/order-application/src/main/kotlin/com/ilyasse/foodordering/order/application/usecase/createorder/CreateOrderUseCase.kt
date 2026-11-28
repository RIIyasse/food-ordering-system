package com.ilyasse.foodordering.order.application.usecase.createorder

import com.ilyasse.foodordering.order.application.usecase.createorder.dto.CreateOrderCommand
import com.ilyasse.foodordering.order.application.usecase.createorder.dto.CreateOrderResponse
import jakarta.validation.Valid

/** Input port: places a new order, validates it against the domain and requests its payment. */
interface CreateOrderUseCase {
    fun createOrder(@Valid createOrderCommand: CreateOrderCommand): CreateOrderResponse
}
