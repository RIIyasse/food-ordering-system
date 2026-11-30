package com.ilyasse.foodordering.payment.application.port.output.messaging.order

import com.ilyasse.foodordering.outbox.OutboxStatus
import com.ilyasse.foodordering.payment.application.outbox.order.OrderOutboxMessage

/**
 * Output port: sends a payment response to order-service. The send is asynchronous:
 * [outboxCallback] is called with COMPLETED or FAILED once the message bus answers.
 */
interface PaymentResponsePublisher {
    fun publish(orderOutboxMessage: OrderOutboxMessage, outboxCallback: (OrderOutboxMessage, OutboxStatus) -> Unit)
}
