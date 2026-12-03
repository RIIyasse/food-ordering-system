package com.ilyasse.foodordering.restaurant.application.port.output.messaging.order

import com.ilyasse.foodordering.restaurant.application.outbox.order.OrderOutboxMessage
import com.ilyasse.foodordering.outbox.OutboxStatus
import java.util.concurrent.CompletableFuture

/**
 * Output port: sends an approval response to order-service. The send is asynchronous: the future completes with COMPLETED once the message
 * bus has the message, FAILED if it refused it, or STARTED if the message could not be sent at all (it stays in the
 * outbox for the next run). It never completes exceptionally.
 */
interface RestaurantApprovalResponsePublisher {
    fun publish(orderOutboxMessage: OrderOutboxMessage): CompletableFuture<OutboxStatus>
}
