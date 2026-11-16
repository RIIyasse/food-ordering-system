package com.ilyasse.foodordering.order.domain.core.entity

import com.ilyasse.foodordering.common.domain.ddd.AggregateRoot
import com.ilyasse.foodordering.common.domain.valueobject.*
import com.ilyasse.foodordering.order.domain.core.exception.OrderDomainException
import com.ilyasse.foodordering.order.domain.core.valueobject.OrderItemID
import com.ilyasse.foodordering.order.domain.core.valueobject.StreetAddress
import com.ilyasse.foodordering.order.domain.core.valueobject.TrackingID

class Order(
    id: OrderID,
    val customerID: CustomerID,
    val restaurantID: RestaurantID,
    val streetAddress: StreetAddress,
    val price: Money,
    val orderItems: List<OrderItem>,
    var trackingID: TrackingID,
    var orderStatus: OrderStatus,
    var failureMessages: MutableList<String> = mutableListOf()
) : AggregateRoot<OrderID>(id) {

    fun initializeOrder() {
        this.id = OrderID.new()
        this.trackingID = TrackingID.new()
        orderStatus = OrderStatus.PENDING
        initializeOrderItems()
    }

    fun validateOrder() {
        validateInitialOrder()
        validateTotalPrice()
        validateItemsPrice()
    }

    private fun validateInitialOrder() {
        if (orderStatus != null || id != null)
            throw OrderDomainException("Order is not in correct state for initialization");
    }

    private fun validateTotalPrice() {
        if (price == null || !price.isGreaterThanZero())
            throw OrderDomainException("Price must be greater than zero.")
    }

    private fun validateItemsPrice() {
        val orderItemsTotal: Money = orderItems.map { orderItem ->
            validateItemPrice(orderItem)
            orderItem.subTotal
        }.sum()

        if (price != orderItemsTotal)
            throw OrderDomainException("total price ${price.amount} is not equal to Order items total : ${orderItemsTotal.amount}")
    }

    private fun validateItemPrice(orderItem: OrderItem) {
        if (!orderItem.isPriceValid())
            throw OrderDomainException("Order item price ${orderItem.price} is not valid for product ${orderItem.product.price}")
    }

    private fun initializeOrderItems() {
        var itemId: Long = 1;
        for (item in orderItems) {
            item.initializeOrderItem(id, OrderItemID(itemId++))
        }
    }

    fun pay() {
        if (orderStatus != OrderStatus.PENDING)
            throw OrderDomainException("Order status ${orderStatus.name} is not pending")
        orderStatus = OrderStatus.PAID
    }

    fun approve() {
        if (orderStatus != OrderStatus.PAID)
            throw OrderDomainException("Order status ${orderStatus.name} is not paid")
        orderStatus = OrderStatus.APPROVED
    }

    fun initCancel(failureMessages: MutableList<String>) {
        if (orderStatus != OrderStatus.PAID)
            throw OrderDomainException("Order is not in correct state for cancel")
        updateFailureMessages(failureMessages)
    }

    fun cancel(failureMessages: MutableList<String>) {
        if (orderStatus !in listOf(OrderStatus.CANCELLING, OrderStatus.PENDING))
            throw OrderDomainException("Order is not in correct state for cancel")
        orderStatus = OrderStatus.CANCELLED
        updateFailureMessages(failureMessages)
    }

    private fun updateFailureMessages(failureMessages: MutableList<String>) {
        if (this.failureMessages != null && failureMessages != null)
            this.failureMessages.addAll(failureMessages.stream().filter { message -> message.isNotEmpty() }.toList())
        if (this.failureMessages == null)
            this.failureMessages = failureMessages;
    }

}