package com.ilyasse.foodordering.customer.application.port.output.messaging

import com.ilyasse.foodordering.customer.application.outbox.CustomerOutboxMessage
import com.ilyasse.foodordering.outbox.OutboxStatus
import java.util.concurrent.CompletableFuture

/**
 * Output port: sends a customer event to the other services. The send is asynchronous: the future completes with COMPLETED once the message
 * bus has the message, FAILED if it refused it, or STARTED if the message could not be sent at all (it stays in the
 * outbox for the next run). It never completes exceptionally.
 */
interface CustomerEventPublisher {
    fun publish(customerOutboxMessage: CustomerOutboxMessage): CompletableFuture<OutboxStatus>
}
