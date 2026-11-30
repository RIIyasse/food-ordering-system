package com.ilyasse.foodordering.restaurant.application.port.output.messaging.order

import com.ilyasse.foodordering.outbox.OutboxStatus
import com.ilyasse.foodordering.restaurant.application.outbox.order.OrderOutboxMessage

/**
 * Output port: sends an approval response to order-service. The send is asynchronous:
 * [outboxCallback] is called with COMPLETED or FAILED once the message bus answers.
 */
interface RestaurantApprovalResponsePublisher {
    fun publish(orderOutboxMessage: OrderOutboxMessage, outboxCallback: (OrderOutboxMessage, OutboxStatus) -> Unit)
}
