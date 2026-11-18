package com.ilyasse.foodordering.order.application.service.mapper

import com.ilyasse.foodordering.common.domain.valueobject.CustomerID
import com.ilyasse.foodordering.common.domain.valueobject.Money
import com.ilyasse.foodordering.common.domain.valueobject.RestaurantID
import com.ilyasse.foodordering.order.application.service.dto.create.CreateOrderCommand
import com.ilyasse.foodordering.order.application.service.dto.create.CreateOrderResponse
import com.ilyasse.foodordering.order.application.service.dto.create.OrderAddress
import com.ilyasse.foodordering.order.application.service.dto.create.OrderItemDTO
import com.ilyasse.foodordering.order.application.service.dto.track.TrackOrderResponse
import com.ilyasse.foodordering.order.domain.core.entity.Order
import com.ilyasse.foodordering.order.domain.core.entity.OrderItem
import com.ilyasse.foodordering.order.domain.core.entity.Restaurant
import com.ilyasse.foodordering.order.domain.core.valueobject.Product
import com.ilyasse.foodordering.order.domain.core.valueobject.ProductID
import com.ilyasse.foodordering.order.domain.core.valueobject.StreetAddress
import org.springframework.stereotype.Component

/** Converts between the use case DTOs and the domain objects, so the DTOs stay free of domain types. */
@Component
class OrderDataMapper {

    /** A Restaurant holding only the ids, used to look up the real restaurant and its products. */
    fun createOrderCommandToRestaurant(command: CreateOrderCommand): Restaurant =
        Restaurant(
            id = RestaurantID(command.restaurantID),
            products = command.items.map { Product(ProductID(it.productID)) }.toMutableList(),
        )

    /** A new Order: it generates its own id and tracking id. */
    fun createOrderCommandToOrder(command: CreateOrderCommand): Order =
        Order(
            customerID = CustomerID(command.customerID),
            restaurantID = RestaurantID(command.restaurantID),
            streetAddress = orderAddressToStreetAddress(command.address),
            price = Money(command.price),
            orderItems = orderItemsToOrderItemEntities(command.items),
        )

    fun orderToCreateOrderResponse(order: Order, message: String): CreateOrderResponse =
        CreateOrderResponse(
            orderTrackingId = order.trackingID.value,
            orderStatus = order.orderStatus,
            message = message,
        )

    private fun orderItemsToOrderItemEntities(items: List<OrderItemDTO>): List<OrderItem> =
        items.map { item ->
            OrderItem(
                product = Product(ProductID(item.productID)),
                quantity = item.quantity,
                price = Money(item.price),
                subTotal = Money(item.subTotal),
            )
        }

    private fun orderAddressToStreetAddress(address: OrderAddress): StreetAddress =
        StreetAddress(street = address.street, city = address.city, postalCode = address.postalCode)

    fun orderToTrackOrderResponse(orderResult: Order): TrackOrderResponse {
        return TrackOrderResponse(
            orderResult.trackingID.value,
            orderResult.orderStatus,
            orderResult.failureMessages
        )
    }
}
