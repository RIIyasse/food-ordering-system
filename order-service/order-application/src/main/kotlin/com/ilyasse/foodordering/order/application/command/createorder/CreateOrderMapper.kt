package com.ilyasse.foodordering.order.application.command.createorder

import com.ilyasse.foodordering.common.domain.valueobject.CustomerId
import com.ilyasse.foodordering.common.domain.valueobject.Money
import com.ilyasse.foodordering.common.domain.valueobject.RestaurantId

import com.ilyasse.foodordering.order.domain.Order
import com.ilyasse.foodordering.order.domain.OrderItem
import com.ilyasse.foodordering.order.domain.Restaurant
import com.ilyasse.foodordering.order.domain.Product
import com.ilyasse.foodordering.order.domain.ProductId
import com.ilyasse.foodordering.order.domain.StreetAddress

internal fun CreateOrderCommand.toDomain(): Order = Order(
        customerId = CustomerId(customerId),
        restaurantId = RestaurantId(restaurantId),
        streetAddress = address.toDomain(),
        price = Money(price),
        orderItems = items.map { item -> item.toDomain() }
    )
internal fun CreateOrderCommand.toRestaurant(): Restaurant = Restaurant(
        id = RestaurantId(restaurantId),
        products = items.map { Product(ProductId(it.productId)) }.toMutableList(),
    )
internal fun StreetAddressDTO.toDomain() = StreetAddress(street, city, postalCode)
internal fun OrderItemDTO.toDomain() = OrderItem(
    product = Product(ProductId(productId)),
    quantity = quantity,
    price = Money(price),
    subTotal = Money(subTotal),
)
