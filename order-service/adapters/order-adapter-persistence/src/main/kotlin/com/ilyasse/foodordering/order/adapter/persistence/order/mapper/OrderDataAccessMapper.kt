package com.ilyasse.foodordering.order.adapter.persistence.order.mapper

import com.ilyasse.foodordering.common.domain.valueobject.CustomerId
import com.ilyasse.foodordering.common.domain.valueobject.Money
import com.ilyasse.foodordering.common.domain.valueobject.OrderId
import com.ilyasse.foodordering.common.domain.valueobject.RestaurantId
import com.ilyasse.foodordering.order.adapter.persistence.order.entity.OrderAddressEntity
import com.ilyasse.foodordering.order.adapter.persistence.order.entity.OrderEntity
import com.ilyasse.foodordering.order.adapter.persistence.order.entity.OrderItemEntity
import com.ilyasse.foodordering.order.domain.entity.Order
import com.ilyasse.foodordering.order.domain.entity.OrderItem
import com.ilyasse.foodordering.order.domain.valueobject.OrderItemId
import com.ilyasse.foodordering.order.domain.valueobject.Product
import com.ilyasse.foodordering.order.domain.valueobject.ProductId
import com.ilyasse.foodordering.order.domain.valueobject.StreetAddress
import com.ilyasse.foodordering.order.domain.valueobject.TrackingId
import org.springframework.stereotype.Component
import java.util.UUID

@Component
class OrderDataAccessMapper {

    fun orderToOrderEntity(order: com.ilyasse.foodordering.order.domain.entity.Order): OrderEntity {
        val orderEntity = OrderEntity(
            id = order.id.value,
            customerId = order.customerId.value,
            restaurantId = order.restaurantId.value,
            trackingId = order.trackingId.value,
            price = order.price.amount,
            orderStatus = order.orderStatus,
            orderPreferences = order.orderPreferences,
            failureMessages = order.failureMessages
                .takeIf { it.isNotEmpty() }
                ?.joinToString(FAILURE_MESSAGE_DELIMITER),
        )
        // Both sides of the bidirectional associations: the children's `order` fills their ORDER_ID column.
        orderEntity.address = order.streetAddress
            ?.let { streetAddressToOrderAddressEntity(it, order.id.value) }
            ?.also { it.order = orderEntity }
        orderEntity.items = order.orderItems
            .map { orderItemToOrderItemEntity(it).also { item -> item.order = orderEntity } }
            .toMutableList()
        return orderEntity
    }

    fun orderEntityToOrder(orderEntity: OrderEntity): com.ilyasse.foodordering.order.domain.entity.Order = Order(
        id = OrderId(orderEntity.id),
        customerId = CustomerId(orderEntity.customerId),
        restaurantId = RestaurantId(orderEntity.restaurantId),
        streetAddress = orderEntity.address?.let(::orderAddressEntityToStreetAddress),
        price = Money(orderEntity.price),
        orderItems = orderEntity.items.map(::orderItemEntityToOrderItem),
        trackingId = TrackingId(orderEntity.trackingId),
        orderStatus = orderEntity.orderStatus,
        orderPreferences = orderEntity.orderPreferences,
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
        id = OrderItemId(orderItemEntity.id),
        // Only the product id is stored with the item; its name and price come from the restaurant when needed.
        product = Product(ProductId(orderItemEntity.productId)),
        quantity = orderItemEntity.quantity,
        price = Money(orderItemEntity.price),
        subTotal = Money(orderItemEntity.subTotal),
    )

    // StreetAddress is a value object without an id. An order has a single address, so the address row reuses the
    // order's id: saving the same order again then updates the row instead of inserting a second one (which would
    // break the UNIQUE order_id constraint).
    private fun streetAddressToOrderAddressEntity(streetAddress: StreetAddress, orderId: UUID) = OrderAddressEntity(
        id = orderId,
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
