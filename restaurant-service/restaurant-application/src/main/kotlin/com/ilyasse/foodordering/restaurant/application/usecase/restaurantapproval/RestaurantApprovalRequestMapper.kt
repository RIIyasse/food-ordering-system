package com.ilyasse.foodordering.restaurant.application.usecase.restaurantapproval

import com.ilyasse.foodordering.common.domain.valueobject.Money
import com.ilyasse.foodordering.common.domain.valueobject.OrderId
import com.ilyasse.foodordering.common.domain.valueobject.OrderStatus
import com.ilyasse.foodordering.common.domain.valueobject.RestaurantId
import com.ilyasse.foodordering.restaurant.application.usecase.restaurantapproval.dto.ProductDTO
import com.ilyasse.foodordering.restaurant.application.usecase.restaurantapproval.dto.RestaurantApprovalRequest
import com.ilyasse.foodordering.restaurant.domain.entity.OrderDetail
import com.ilyasse.foodordering.restaurant.domain.entity.Product
import com.ilyasse.foodordering.restaurant.domain.entity.Restaurant
import com.ilyasse.foodordering.restaurant.domain.valueobject.ProductId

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
