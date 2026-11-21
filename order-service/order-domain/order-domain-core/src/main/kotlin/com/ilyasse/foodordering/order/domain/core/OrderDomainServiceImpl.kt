package com.ilyasse.foodordering.order.domain.core

import com.ilyasse.foodordering.order.domain.core.entity.Order
import com.ilyasse.foodordering.order.domain.core.entity.Restaurant
import com.ilyasse.foodordering.order.domain.core.event.OrderCancelledEvent
import com.ilyasse.foodordering.order.domain.core.event.OrderCreatedEvent
import com.ilyasse.foodordering.order.domain.core.event.OrderPaidEvent
import com.ilyasse.foodordering.order.domain.core.exception.OrderDomainException
import org.slf4j.LoggerFactory


class OrderDomainServiceImpl : OrderDomainService {

    private val log = LoggerFactory.getLogger(javaClass)

    override fun validateAndInitiateOrder(
        order: Order,
        restaurant: Restaurant
    ): OrderCreatedEvent {
        validateRestaurant(restaurant)
        setOrderProductInformation(order, restaurant)
        order.validateOrder()
        order.initializeOrder()
        log.info("Order with id: {} is initiated", order.id.value);
        return OrderCreatedEvent(order.id, order)
    }

    private fun setOrderProductInformation(
        order: Order,
        restaurant: Restaurant
    ) {
        order.orderItems.forEach { orderItem ->
            restaurant.products.forEach { restaurantProduct ->
                val currentProduct = orderItem.product
                if (currentProduct == restaurantProduct) {
                    // The restaurant's own products always carry a name and price; a missing one is bad data.
                    currentProduct.updateWithConfirmedNameAndPrice(
                        restaurantProduct.name
                            ?: throw OrderDomainException("Product ${restaurantProduct.id.value} has no name in restaurant ${restaurant.id.value}"),
                        restaurantProduct.price
                            ?: throw OrderDomainException("Product ${restaurantProduct.id.value} has no price in restaurant ${restaurant.id.value}")
                    )
                }
            }
        }
    }

    private fun validateRestaurant(restaurant: Restaurant) {
        if (!restaurant.active)
            throw OrderDomainException("Restaurant ${restaurant.id} is not active !")
    }

    override fun payOrder(order: Order): OrderPaidEvent {
        order.pay()
        log.info("Order with id: {} is paid", order.id.value);
        return OrderPaidEvent(order.id, order)
    }

    override fun approveOrder(order: Order) {
        order.approve()
        log.info("Order with id: {} is approved", order.id.value);
    }

    override fun cancelOrderPayment(
        order: Order,
        failuresMessages: MutableList<String>
    ): OrderCancelledEvent {
        order.initCancel(failuresMessages)
        log.info("Order payment is cancelling for order id: {}", order.id.value)
        return OrderCancelledEvent(order.id, order)
    }

    override fun cancelOrder(
        order: Order,
        failuresMessages: MutableList<String>
    ) {
        order.cancel(failuresMessages);
        log.info("Order with id: {} is cancelled", order.id.value);
    }
}