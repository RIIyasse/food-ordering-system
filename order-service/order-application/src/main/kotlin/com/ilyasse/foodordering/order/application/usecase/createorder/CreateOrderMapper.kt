package com.ilyasse.foodordering.order.application.usecase.createorder

import com.ilyasse.foodordering.common.domain.valueobject.CustomerId
import com.ilyasse.foodordering.common.domain.valueobject.Money
import com.ilyasse.foodordering.common.domain.valueobject.RestaurantId
import com.ilyasse.foodordering.order.application.usecase.createorder.dto.CreateOrderCommand
import com.ilyasse.foodordering.order.application.usecase.createorder.dto.OrderItemDTO
import com.ilyasse.foodordering.order.application.usecase.createorder.dto.StreetAddressDTO
import com.ilyasse.foodordering.order.domain.entity.Order
import com.ilyasse.foodordering.order.domain.entity.OrderItem
import com.ilyasse.foodordering.order.domain.entity.Restaurant
import com.ilyasse.foodordering.order.domain.valueobject.Product
import com.ilyasse.foodordering.order.domain.valueobject.ProductId
import com.ilyasse.foodordering.order.domain.valueobject.StreetAddress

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
