package com.ilyasse.foodordering.order.application.usecase.createorder

import com.ilyasse.foodordering.common.domain.valueobject.CustomerId
import com.ilyasse.foodordering.common.domain.valueobject.Money
import com.ilyasse.foodordering.common.domain.valueobject.OrderPreferences
import com.ilyasse.foodordering.common.domain.valueobject.RestaurantId
import com.ilyasse.foodordering.common.domain.valueobject.SpiceLevel
import com.ilyasse.foodordering.order.application.usecase.createorder.dto.CreateOrderCommand
import com.ilyasse.foodordering.order.application.usecase.createorder.dto.StreetAddressDTO
import com.ilyasse.foodordering.order.application.usecase.createorder.dto.OrderItemDTO
import com.ilyasse.foodordering.order.domain.entity.Customer
import com.ilyasse.foodordering.order.domain.entity.Restaurant
import com.ilyasse.foodordering.order.domain.valueobject.Product
import com.ilyasse.foodordering.order.domain.valueobject.ProductId
import java.math.BigDecimal
import java.util.UUID

/*
 * Test data builders. Every builder starts from valid defaults, so a test only spells out
 * the values it is about:
 *
 *   val burger = product(name = "burger", price = "50.00")
 *   val restaurant = restaurant { products(burger) }
 *   val command = createOrderCommand {
 *       restaurantId = restaurant.id.value
 *       item(burger, quantity = 2)   // price from the product, subtotal = price x quantity
 *   }                                // total price = sum of the subtotals
 */

/** Stops a builder's properties from being used inside another builder's block by mistake. */
@DslMarker
annotation class OrderTestDsl

fun product(name: String, price: String, id: UUID = UUID.randomUUID()): Product =
    Product(ProductId(id), name, Money(price))

fun customer(id: UUID = UUID.randomUUID()): Customer = Customer(CustomerId(id), "user", "First", "Last")

/** What the note interpreter would return for notes like "no onions, extra spicy, leave at the door". */
fun orderPreferences(
    removeIngredients: List<String> = listOf("onions"),
    addIngredients: List<String> = emptyList(),
    spiceLevel: SpiceLevel = SpiceLevel.HIGH,
    specialInstructions: String = "",
    deliveryInstructions: String = "leave at the door",
): OrderPreferences =
    OrderPreferences(removeIngredients, addIngredients, spiceLevel, specialInstructions, deliveryInstructions)

@OrderTestDsl
class RestaurantBuilder {
    var id: UUID = UUID.randomUUID()
    var active: Boolean = true
    private val products = mutableListOf<Product>()

    fun products(vararg products: Product) {
        this.products += products
    }

    fun build(): Restaurant = Restaurant(RestaurantId(id), products.toMutableList(), active)
}

fun restaurant(block: RestaurantBuilder.() -> Unit = {}): Restaurant =
    RestaurantBuilder().apply(block).build()

@OrderTestDsl
class StreetAddressBuilder {
    var street: String = "street_1"
    var postalCode: String = "1000AB"
    var city: String = "Paris"

    fun build(): StreetAddressDTO = StreetAddressDTO(street = street, city = city, postalCode = postalCode)
}

@OrderTestDsl
class CreateOrderCommandBuilder {
    var customerId: UUID = UUID.randomUUID()
    var restaurantId: UUID = UUID.randomUUID()

    /** The order's total. When not set, it is the sum of the items' subtotals. */
    var totalPrice: String? = null

    /** Free-text notes from the customer, read by the order note interpreter. */
    var orderNotes: String? = null

    private var address: StreetAddressDTO = StreetAddressBuilder().build()
    private val items = mutableListOf<OrderItemDTO>()

    fun address(block: StreetAddressBuilder.() -> Unit) {
        address = StreetAddressBuilder().apply(block).build()
    }

    /**
     * Adds an item for [product]. Its unit [price] defaults to the product's price,
     * and its subtotal is always unit price x [quantity].
     */
    fun item(product: Product, quantity: Int = 1, price: String? = null) {
        val unitPrice = price?.let(::BigDecimal)
            ?: requireNotNull(product.price) { "Product ${product.id.value} has no price" }.amount
        items += OrderItemDTO(
            productId = product.id.value,
            quantity = quantity,
            price = unitPrice,
            subTotal = unitPrice * quantity.toBigDecimal(),
        )
    }

    fun build(): CreateOrderCommand = CreateOrderCommand(
        customerId = customerId,
        restaurantId = restaurantId,
        price = totalPrice?.let(::BigDecimal) ?: items.sumOf { it.subTotal },
        items = items.toList(),
        address = address,
        orderNotes = orderNotes,
    )
}

fun createOrderCommand(block: CreateOrderCommandBuilder.() -> Unit): CreateOrderCommand =
    CreateOrderCommandBuilder().apply(block).build()
