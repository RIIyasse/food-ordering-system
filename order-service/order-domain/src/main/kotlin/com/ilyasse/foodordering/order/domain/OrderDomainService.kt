package com.ilyasse.foodordering.order.domain

interface OrderDomainService {
    fun validateAndInitiateOrder(order: Order, restaurant : Restaurant) : OrderCreatedEvent
    fun payOrder(order: Order) : OrderPaidEvent
    fun approveOrder(order: Order)
    fun initiateCancel(order: Order, failuresMessages : MutableList<String>) : OrderCancellingEvent
    fun cancelOrder(order: Order, failuresMessages : MutableList<String>)
}