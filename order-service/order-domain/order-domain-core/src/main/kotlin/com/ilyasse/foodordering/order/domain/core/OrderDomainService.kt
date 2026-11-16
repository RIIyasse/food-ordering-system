package com.ilyasse.foodordering.order.domain.core

import com.ilyasse.foodordering.order.domain.core.entity.Order
import com.ilyasse.foodordering.order.domain.core.entity.Restaurant
import com.ilyasse.foodordering.order.domain.core.event.OrderCancelledEvent
import com.ilyasse.foodordering.order.domain.core.event.OrderCreatedEvent
import com.ilyasse.foodordering.order.domain.core.event.OrderPaidEvent

interface OrderDomainService {
    fun validateAndInitiateOrder(order: Order, restaurant : Restaurant) : OrderCreatedEvent
    fun payOrder(order: Order) : OrderPaidEvent
    fun approveOrder(order: Order)
    fun cancelOrderPayment(order: Order, failuresMessages : MutableList<String>) : OrderCancelledEvent
    fun cancelOrder(order: Order, failuresMessages : MutableList<String>)
}