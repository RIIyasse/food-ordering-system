package com.ilyasse.foodordering.restaurant.application.command.restaurantapproval

import com.ilyasse.foodordering.common.domain.valueobject.Money
import com.ilyasse.foodordering.common.domain.valueobject.OrderId
import com.ilyasse.foodordering.common.domain.valueobject.OrderStatus
import com.ilyasse.foodordering.common.domain.valueobject.RestaurantId

import com.ilyasse.foodordering.restaurant.domain.OrderDetail
import com.ilyasse.foodordering.restaurant.domain.Product
import com.ilyasse.foodordering.restaurant.domain.Restaurant
import com.ilyasse.foodordering.restaurant.domain.ProductId

/** The restaurant and the order as the request describes them: the products only carry their id and quantity. */
internal fun RestaurantApprovalRequest.toDomain(): Restaurant = Restaurant(
    id = RestaurantId(restaurantId),
    orderDetail = OrderDetail(
        id = OrderId(orderId),
        orderStatus = OrderStatus.valueOf(restaurantOrderStatus.name),
        totalAmount = Money(price),
        products = products.map { it.toDomain() },
    ),
)

internal fun ProductDTO.toDomain() = Product(id = ProductId(id), quantity = quantity)
