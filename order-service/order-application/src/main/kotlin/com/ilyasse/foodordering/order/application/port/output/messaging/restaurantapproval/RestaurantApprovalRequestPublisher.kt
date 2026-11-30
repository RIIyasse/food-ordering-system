package com.ilyasse.foodordering.order.application.port.output.messaging.restaurantapproval

import com.ilyasse.foodordering.order.application.outbox.restaurantapproval.RestaurantApprovalOutboxMessage
import com.ilyasse.foodordering.outbox.OutboxStatus
import java.util.function.BiConsumer


interface RestaurantApprovalRequestPublisher {
    fun publish(
        restaurantApprovalOutboxMessage: RestaurantApprovalOutboxMessage,
        outboxCallback: BiConsumer<RestaurantApprovalOutboxMessage, OutboxStatus>
    )
}