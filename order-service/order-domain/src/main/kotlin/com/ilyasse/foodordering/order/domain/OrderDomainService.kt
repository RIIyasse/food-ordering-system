package com.ilyasse.foodordering.order.domain

import com.ilyasse.foodordering.order.domain.entity.Order
import com.ilyasse.foodordering.order.domain.entity.Restaurant
import com.ilyasse.foodordering.order.domain.event.OrderCancelledEvent
import com.ilyasse.foodordering.order.domain.event.OrderCreatedEvent
import com.ilyasse.foodordering.order.domain.event.OrderPaidEvent

interface OrderDomainService {
    fun validateAndInitiateOrder(order: Order, restaurant : Restaurant) : OrderCreatedEvent
    fun payOrder(order: Order) : OrderPaidEvent
    fun approveOrder(order: Order)
    fun cancelOrderPayment(order: Order, failuresMessages : MutableList<String>) : OrderCancelledEvent
    fun cancelOrder(order: Order, failuresMessages : MutableList<String>)
}