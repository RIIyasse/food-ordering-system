package com.ilyasse.foodordering.order.domain.core

import com.ilyasse.foodordering.common.domain.valueobject.CustomerId
import com.ilyasse.foodordering.common.domain.valueobject.Money
import com.ilyasse.foodordering.common.domain.valueobject.OrderStatus
import com.ilyasse.foodordering.common.domain.valueobject.RestaurantId
import com.ilyasse.foodordering.order.domain.core.entity.Order
import com.ilyasse.foodordering.order.domain.core.entity.OrderItem
import com.ilyasse.foodordering.order.domain.core.entity.Restaurant
import com.ilyasse.foodordering.order.domain.core.exception.OrderDomainException
import com.ilyasse.foodordering.order.domain.core.valueobject.OrderItemId
import com.ilyasse.foodordering.order.domain.core.valueobject.Product
import com.ilyasse.foodordering.order.domain.core.valueobject.ProductId
import com.ilyasse.foodordering.order.domain.core.valueobject.StreetAddress
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatExceptionOfType
import org.junit.jupiter.api.Test
import java.util.UUID

/**
 * The order creation rules, tested on plain domain objects: no Spring, no mocks.
 *
 * An order arrives the way the application service builds it from a request: each item's product
 * carries only its id. [OrderDomainServiceImpl.validateAndInitiateOrder] fills in the name and price
 * from the restaurant's catalogue, then checks the prices against it.
 */
class OrderDomainServiceImplTest {
    private val orderDomainService = OrderDomainServiceImpl()

    // The restaurant's catalogue: these products carry the confirmed name and price.
    private val burger = Product(ProductId(UUID.randomUUID()), "burger", Money("50.00"))
    private val pizza = Product(ProductId(UUID.randomUUID()), "pizza", Money("50.00"))
    private val restaurant = restaurant(active = true, burger, pizza)

    @Test
    fun `initiates a valid order as PENDING and returns its created event`() {
        val order = order(item(burger, quantity = 1), item(pizza, quantity = 3), total = "200.00")

        val event = orderDomainService.validateAndInitiateOrder(order, restaurant)

        assertThat(event.order.id).isEqualTo(order.id)
        assertThat(order.orderStatus).isEqualTo(OrderStatus.PENDING)
    }

    @Test
    fun `numbers the order items from 1`() {
        val order = order(item(burger, quantity = 1), item(pizza, quantity = 3), total = "200.00")

        orderDomainService.validateAndInitiateOrder(order, restaurant)

        assertThat(order.orderItems.map { it.id }).containsExactly(OrderItemId(1), OrderItemId(2))
    }

    @Test
    fun `confirms each product's name and price from the restaurant`() {
        val order = order(item(burger, quantity = 2), total = "100.00")

        orderDomainService.validateAndInitiateOrder(order, restaurant)

        val product = order.orderItems.single().product
        assertThat(product.name).isEqualTo("burger")
        assertThat(product.price).isEqualTo(Money("50.00"))
    }

    @Test
    fun `rejects order when restaurant is inactive`() {
        val closedRestaurant = restaurant(active = false, burger, pizza)
        val order = order(item(burger, quantity = 1), total = "50.00")

        assertRejected(order, closedRestaurant, "is not active")
    }

    @Test
    fun `rejects order when total price is zero`() {
        assertRejected(order(total = "0.00"), restaurant, "Price must be greater than zero")
    }

    @Test
    fun `rejects order when total price is negative`() {
        assertRejected(order(total = "-10.00"), restaurant, "Price must be greater than zero")
    }

    @Test
    fun `rejects order when total price does not match the items`() {
        val order = order(item(burger, quantity = 1), item(pizza, quantity = 3), total = "250.00")

        assertRejected(order, restaurant, "is not equal to Order items total")
    }

    // No rule targets these two cases: today the total and item price checks catch them. The tests only
    // require a rejection, so adding a dedicated rule (with its own message) will not break them.
    @Test
    fun `rejects order with no items`() {
        assertRejected(order(total = "50.00"), restaurant)
    }

    @Test
    fun `rejects order when an item price differs from the restaurant's`() {
        val order = order(item(burger, quantity = 1, unitPrice = "60.00"), total = "60.00")

        assertRejected(order, restaurant, "is not valid for product")
    }

    @Test
    fun `rejects order when an item subtotal is not unit price times quantity`() {
        val order = order(item(burger, quantity = 2, subTotal = "50.00"), total = "50.00")

        assertRejected(order, restaurant, "is not valid for product")
    }

    @Test
    fun `rejects order when an item is not sold by the restaurant`() {
        val unknown = Product(ProductId(UUID.randomUUID()), "sushi", Money("50.00"))
        val order = order(item(unknown, quantity = 1), total = "50.00")

        assertRejected(order, restaurant)
    }

    /**
     * [reason] is a short fragment of the message, checked so the test fails if a different rule rejects
     * the order. Leave it null when no rule targets the case and any rejection is correct.
     */
    private fun assertRejected(order: Order, restaurant: Restaurant, reason: String? = null) {
        val rejection = assertThatExceptionOfType(OrderDomainException::class.java)
            .isThrownBy { orderDomainService.validateAndInitiateOrder(order, restaurant) }
        if (reason != null) rejection.withMessageContaining(reason)
    }

    private fun restaurant(active: Boolean, vararg products: Product) =
        Restaurant(RestaurantId(UUID.randomUUID()), products.toMutableList(), active)

    private fun order(vararg items: OrderItem, total: String) = Order(
        customerId = CustomerId(UUID.randomUUID()),
        restaurantId = restaurant.id,
        streetAddress = StreetAddress("street_1", "Paris", "1000AB"),
        price = Money(total),
        orderItems = items.toList(),
    )

    /**
     * An order line for [product] as it arrives from a request: the product carries only its id.
     * [unitPrice] defaults to the catalogue price and [subTotal] to unit price x [quantity].
     */
    private fun item(
        product: Product,
        quantity: Int,
        unitPrice: String? = null,
        subTotal: String? = null,
    ): OrderItem {
        val price = unitPrice?.let(::Money) ?: requireNotNull(product.price)
        return OrderItem(
            product = Product(product.id),
            quantity = quantity,
            price = price,
            subTotal = subTotal?.let(::Money) ?: price.multiply(quantity),
        )
    }
}
