package com.ilyasse.foodordering.payment.application.port.output.messaging.order

import com.ilyasse.foodordering.payment.application.outbox.order.PaymentResponsePayload
import java.util.UUID

/**
 * Output port: publishes a payment response for order-service in the caller's transaction, to be sent once it commits
 * (`outbox_event`, read by Debezium).
 */
interface PaymentResponsePublisher {
    fun publish(sagaId: UUID, response: PaymentResponsePayload)
}
