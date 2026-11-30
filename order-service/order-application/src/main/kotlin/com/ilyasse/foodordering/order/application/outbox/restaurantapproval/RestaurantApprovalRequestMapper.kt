package com.ilyasse.foodordering.order.application.outbox.restaurantapproval

import com.ilyasse.foodordering.common.domain.valueobject.RestaurantOrderStatus
import com.ilyasse.foodordering.order.domain.event.OrderPaidEvent
import java.time.ZoneOffset
import kotlin.time.toJavaInstant

// Domain event -> restaurant approval request: the event says what happened to the order, the request says
// what we ask restaurant-service to do about it.

/** The order was paid: ask restaurant-service to approve or reject it. */
internal fun OrderPaidEvent.toRestaurantApprovalRequest(): RestaurantApprovalRequestPayload = RestaurantApprovalRequestPayload(
    orderId = order.id.value.toString(),
    restaurantId = order.restaurantId.value.toString(),
    price = order.price.amount,
    createdAt = occuredAt.toJavaInstant().atZone(ZoneOffset.UTC),
    restaurantOrderStatus = RestaurantOrderStatus.PAID.name,
    products = order.orderItems.map { item ->
        RestaurantApprovalRequestProduct(id = item.product.id.value.toString(), quantity = item.quantity)
    }
)
