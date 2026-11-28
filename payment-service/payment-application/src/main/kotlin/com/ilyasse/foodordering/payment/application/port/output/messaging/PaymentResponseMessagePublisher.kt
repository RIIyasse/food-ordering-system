package com.ilyasse.foodordering.payment.application.port.output.messaging

import com.ilyasse.foodordering.outbox.OutboxStatus
import com.ilyasse.foodordering.payment.application.outbox.model.OrderOutboxMessage

/**
 * Output port: sends a payment response to the order service. The send is asynchronous:
 * [outboxCallback] is called with COMPLETED or FAILED once the message bus answers.
 */
interface PaymentResponseMessagePublisher {
    fun publish(orderOutboxMessage: OrderOutboxMessage, outboxCallback: (OrderOutboxMessage, OutboxStatus) -> Unit)
}
