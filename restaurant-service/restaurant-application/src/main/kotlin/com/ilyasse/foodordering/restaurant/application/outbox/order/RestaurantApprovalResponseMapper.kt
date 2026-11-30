package com.ilyasse.foodordering.restaurant.application.outbox.order

import com.ilyasse.foodordering.restaurant.domain.event.OrderApprovalEvent
import kotlin.time.toJavaInstant

// Domain event -> approval response: the event says what the restaurant decided, the response tells
// order-service about it.

/** The order was approved or rejected: answer order-service with the decision and its reasons. */
internal fun OrderApprovalEvent.toRestaurantApprovalResponse(): RestaurantApprovalResponsePayload =
    RestaurantApprovalResponsePayload(
        orderId = orderApproval.orderId.value,
        restaurantId = aggregateId.value,
        createdAt = occuredAt.toJavaInstant(),
        orderApprovalStatus = orderApproval.approvalStatus,
        failureMessages = failureMessages,
    )
