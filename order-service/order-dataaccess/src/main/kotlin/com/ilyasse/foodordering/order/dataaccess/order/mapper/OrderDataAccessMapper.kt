package com.ilyasse.foodordering.order.dataaccess.order.mapper

import com.ilyasse.foodordering.common.domain.valueobject.CustomerID
import com.ilyasse.foodordering.common.domain.valueobject.Money
import com.ilyasse.foodordering.common.domain.valueobject.OrderID
import com.ilyasse.foodordering.common.domain.valueobject.RestaurantID
import com.ilyasse.foodordering.order.dataaccess.order.entity.OrderAddressEntity
import com.ilyasse.foodordering.order.dataaccess.order.entity.OrderEntity
import com.ilyasse.foodordering.order.dataaccess.order.entity.OrderItemEntity
import com.ilyasse.foodordering.order.domain.core.entity.Order
import com.ilyasse.foodordering.order.domain.core.entity.OrderItem
import com.ilyasse.foodordering.order.domain.core.valueobject.OrderItemID
import com.ilyasse.foodordering.order.domain.core.valueobject.Product
import com.ilyasse.foodordering.order.domain.core.valueobject.ProductID
import com.ilyasse.foodordering.order.domain.core.valueobject.StreetAddress
import com.ilyasse.foodordering.order.domain.core.valueobject.TrackingID
import org.springframework.stereotype.Component
import java.util.UUID

@Component
class OrderDataAccessMapper {

    fun orderToOrderEntity(order: Order): OrderEntity {
        val orderEntity = OrderEntity(
            id = order.id.value,
            customerId = order.customerID.value,
            restaurantId = order.restaurantID.value,
            trackingId = order.trackingID.value,
            price = order.price.amount,
            orderStatus = order.orderStatus,
            failureMessages = order.failureMessages
                .takeIf { it.isNotEmpty() }
                ?.joinToString(FAILURE_MESSAGE_DELIMITER),
        )
        // Both sides of the bidirectional associations: the children's `order` fills their ORDER_ID column.
        orderEntity.address = order.streetAddress?.let(::streetAddressToOrderAddressEntity)?.also { it.order = orderEntity }
        orderEntity.items = order.orderItems
            .map { orderItemToOrderItemEntity(it).also { item -> item.order = orderEntity } }
            .toMutableList()
        return orderEntity
    }

    fun orderEntityToOrder(orderEntity: OrderEntity): Order = Order(
        id = OrderID(orderEntity.id),
        customerID = CustomerID(orderEntity.customerId),
        restaurantID = RestaurantID(orderEntity.restaurantId),
        streetAddress = orderEntity.address?.let(::orderAddressEntityToStreetAddress),
        price = Money(orderEntity.price),
        orderItems = orderEntity.items.map(::orderItemEntityToOrderItem),
        trackingID = TrackingID(orderEntity.trackingId),
        orderStatus = orderEntity.orderStatus,
        failureMessages = orderEntity.failureMessages
            ?.split(FAILURE_MESSAGE_DELIMITER)
            ?.toMutableList()
            ?: mutableListOf(),
    )

    private fun orderItemToOrderItemEntity(orderItem: OrderItem) = OrderItemEntity(
        id = orderItem.id.value,
        productId = orderItem.product.id.value,
        price = orderItem.price.amount,
        quantity = orderItem.quantity,
        subTotal = orderItem.subTotal.amount,
    )

    private fun orderItemEntityToOrderItem(orderItemEntity: OrderItemEntity) = OrderItem(
        id = OrderItemID(orderItemEntity.id),
        // Only the product id is stored with the item; its name and price come from the restaurant when needed.
        product = Product(ProductID(orderItemEntity.productId)),
        quantity = orderItemEntity.quantity,
        price = Money(orderItemEntity.price),
        subTotal = Money(orderItemEntity.subTotal),
    )

    // StreetAddress is a value object without an id, so the address row gets a new one.
    private fun streetAddressToOrderAddressEntity(streetAddress: StreetAddress) = OrderAddressEntity(
        id = UUID.randomUUID(),
        street = streetAddress.street,
        postalCode = streetAddress.postalCode,
        city = streetAddress.city,
    )

    private fun orderAddressEntityToStreetAddress(address: OrderAddressEntity) = StreetAddress(
        street = address.street,
        city = address.city,
        postalCode = address.postalCode,
    )

    private companion object {
        // failureMessages is a single text column: the list is stored joined with this delimiter.
        const val FAILURE_MESSAGE_DELIMITER = ","
    }
}
