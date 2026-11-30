package com.ilyasse.foodordering.order.domain.entity

import com.ilyasse.foodordering.common.domain.ddd.AggregateRoot
import com.ilyasse.foodordering.common.domain.valueobject.CustomerId
import com.ilyasse.foodordering.common.domain.valueobject.Money
import com.ilyasse.foodordering.common.domain.valueobject.OrderId
import com.ilyasse.foodordering.common.domain.valueobject.OrderPreferences
import com.ilyasse.foodordering.common.domain.valueobject.OrderStatus
import com.ilyasse.foodordering.common.domain.valueobject.RestaurantId
import com.ilyasse.foodordering.common.domain.valueobject.sum
import com.ilyasse.foodordering.order.domain.exception.OrderDomainException
import com.ilyasse.foodordering.order.domain.valueobject.OrderItemId
import com.ilyasse.foodordering.order.domain.valueobject.StreetAddress
import com.ilyasse.foodordering.order.domain.valueobject.TrackingId

class Order(
    val customerId: CustomerId,
    val restaurantId: RestaurantId,
    val streetAddress: StreetAddress?,
    val price: Money,
    val orderItems: List<OrderItem>,
    override var id: OrderId = OrderId.new(),
    var trackingId: TrackingId = TrackingId.new(),
    var orderStatus: OrderStatus = OrderStatus.PENDING,
    var orderPreferences: OrderPreferences? = null,
    var failureMessages: MutableList<String> = mutableListOf()
) : AggregateRoot<OrderId>(id) {

    // id and trackingId are generated once, by the constructor defaults.
    fun initializeOrder() {
        orderStatus = OrderStatus.PENDING
        initializeOrderItems()
    }

    fun validateOrder() {
        validateTotalPrice()
        validateItemsPrice()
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
            item.initializeOrderItem(OrderItemId(itemId++))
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

    /** The restaurant rejected a paid order: the order waits for its refund before it is cancelled. */
    fun initiateCancel(failureMessages: MutableList<String>) {
        if (orderStatus != OrderStatus.PAID)
            throw OrderDomainException("Order is not in correct state for cancel")
        orderStatus = OrderStatus.CANCELLING
        updateFailureMessages(failureMessages)
    }

    /** Ends the order: either its payment failed (PENDING) or its refund is done (CANCELLING). */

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

    fun updateOrderPreferences(orderPreferences: OrderPreferences) {
        this.orderPreferences = orderPreferences
    }
}