package com.ilyasse.foodordering.payment.application.port.output.messaging.order

import com.ilyasse.foodordering.payment.application.outbox.order.OrderOutboxMessage
import com.ilyasse.foodordering.outbox.OutboxStatus
import java.util.concurrent.CompletableFuture

/**
 * Output port: sends a payment response to order-service. The send is asynchronous: the future completes with COMPLETED once the message
 * bus has the message, FAILED if it refused it, or STARTED if the message could not be sent at all (it stays in the
 * outbox for the next run). It never completes exceptionally.
 */
interface PaymentResponsePublisher {
    fun publish(orderOutboxMessage: OrderOutboxMessage): CompletableFuture<OutboxStatus>
}
