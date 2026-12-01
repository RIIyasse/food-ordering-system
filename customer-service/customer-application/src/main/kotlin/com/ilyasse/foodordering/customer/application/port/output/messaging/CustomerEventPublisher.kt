package com.ilyasse.foodordering.customer.application.port.output.messaging

import com.ilyasse.foodordering.customer.application.outbox.CustomerOutboxMessage
import com.ilyasse.foodordering.outbox.OutboxStatus

/**
 * Output port: tells the other services about a change to a customer. The send is asynchronous:
 * [outboxCallback] is called with COMPLETED or FAILED once the message bus answers.
 */
interface CustomerEventPublisher {
    fun publish(customerOutboxMessage: CustomerOutboxMessage, outboxCallback: (CustomerOutboxMessage, OutboxStatus) -> Unit)
}
