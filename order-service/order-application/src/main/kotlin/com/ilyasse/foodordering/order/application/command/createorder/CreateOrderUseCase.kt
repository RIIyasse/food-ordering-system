package com.ilyasse.foodordering.order.application.command.createorder

import jakarta.validation.Valid

/** Input port: places a new order, validates it against the domain and requests its payment. */
interface CreateOrderUseCase {
    fun createOrder(@Valid createOrderCommand: CreateOrderCommand): CreateOrderResponse
}
