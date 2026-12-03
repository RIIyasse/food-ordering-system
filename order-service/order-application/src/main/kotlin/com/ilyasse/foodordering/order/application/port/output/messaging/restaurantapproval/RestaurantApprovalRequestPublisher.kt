package com.ilyasse.foodordering.order.application.port.output.messaging.restaurantapproval

import com.ilyasse.foodordering.order.application.outbox.restaurantapproval.RestaurantApprovalOutboxMessage
import com.ilyasse.foodordering.outbox.OutboxStatus
import java.util.concurrent.CompletableFuture

/**
 * Output port: sends an approval request to restaurant-service. The send is asynchronous: the future completes with COMPLETED once the message
 * bus has the message, FAILED if it refused it, or STARTED if the message could not be sent at all (it stays in the
 * outbox for the next run). It never completes exceptionally.
 */
interface RestaurantApprovalRequestPublisher {
    fun publish(restaurantApprovalOutboxMessage: RestaurantApprovalOutboxMessage): CompletableFuture<OutboxStatus>
}
