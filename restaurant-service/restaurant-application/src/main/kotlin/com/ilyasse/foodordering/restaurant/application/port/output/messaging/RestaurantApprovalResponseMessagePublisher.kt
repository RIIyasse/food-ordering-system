package com.ilyasse.foodordering.restaurant.application.port.output.messaging

import com.ilyasse.foodordering.outbox.OutboxStatus
import com.ilyasse.foodordering.restaurant.application.outbox.model.OrderOutboxMessage

/**
 * Output port: sends an approval response to the order service. The send is asynchronous:
 * [outboxCallback] is called with COMPLETED or FAILED once the message bus answers.
 */
interface RestaurantApprovalResponseMessagePublisher {
    fun publish(orderOutboxMessage: OrderOutboxMessage, outboxCallback: (OrderOutboxMessage, OutboxStatus) -> Unit)
}
