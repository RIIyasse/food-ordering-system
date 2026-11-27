package com.ilyasse.foodordering.order.application.mapper

import com.ilyasse.foodordering.common.domain.valueobject.CustomerId
import com.ilyasse.foodordering.common.domain.valueobject.Money
import com.ilyasse.foodordering.common.domain.valueobject.RestaurantId
import com.ilyasse.foodordering.order.application.port.input.usecase.dto.createorder.CreateOrderCommand
import com.ilyasse.foodordering.order.application.port.input.usecase.dto.createorder.CreateOrderResponse
import com.ilyasse.foodordering.order.application.port.input.usecase.dto.createorder.OrderAddress
import com.ilyasse.foodordering.order.application.port.input.usecase.dto.createorder.OrderItemDTO
import com.ilyasse.foodordering.order.application.port.input.usecase.dto.trackorder.TrackOrderResponse
import com.ilyasse.foodordering.order.domain.entity.Order
import com.ilyasse.foodordering.order.domain.entity.OrderItem
import com.ilyasse.foodordering.order.domain.entity.Restaurant
import com.ilyasse.foodordering.order.domain.valueobject.Product
import com.ilyasse.foodordering.order.domain.valueobject.ProductId
import com.ilyasse.foodordering.order.domain.valueobject.StreetAddress
import org.springframework.stereotype.Component

/** Converts between the use case DTOs and the domain objects, so the DTOs stay free of domain types. */
@Component
internal class OrderDataMapper {

    /** A Restaurant holding only the ids, used to look up the real restaurant and its products. */
    fun createOrderCommandToRestaurant(command: CreateOrderCommand): Restaurant =
        Restaurant(
            id = RestaurantId(command.restaurantId),
            products = command.items.map { Product(ProductId(it.productId)) }.toMutableList(),
        )

    /** A new Order: it generates its own id and tracking id. */
    fun createOrderCommandToOrder(command: CreateOrderCommand): Order =
        Order(
            customerId = CustomerId(command.customerId),
            restaurantId = RestaurantId(command.restaurantId),
            streetAddress = orderAddressToStreetAddress(command.address),
            price = Money(command.price),
            orderItems = orderItemsToOrderItemEntities(command.items),
        )

    fun orderToCreateOrderResponse(order: Order, message: String): CreateOrderResponse =
        CreateOrderResponse(
            orderTrackingId = order.trackingId.value,
            orderStatus = order.orderStatus,
            message = message,
        )

    private fun orderItemsToOrderItemEntities(items: List<OrderItemDTO>): List<OrderItem> =
        items.map { item ->
            OrderItem(
                product = Product(ProductId(item.productId)),
                quantity = item.quantity,
                price = Money(item.price),
                subTotal = Money(item.subTotal),
            )
        }

    private fun orderAddressToStreetAddress(address: OrderAddress): StreetAddress =
        StreetAddress(street = address.street, city = address.city, postalCode = address.postalCode)

    fun orderToTrackOrderResponse(orderResult: Order): TrackOrderResponse {
        return TrackOrderResponse(
            orderResult.trackingId.value,
            orderResult.orderStatus,
            orderResult.failureMessages
        )
    }
}
