package com.ilyasse.foodordering.order.application.port.output.messaging.payment

import com.ilyasse.foodordering.order.application.outbox.payment.PaymentRequestPayload
import java.util.UUID

/**
 * Output port: publishes a payment request (pay or refund) in the caller's transaction, to be sent once it commits
 * (`outbox_event`, read by Debezium).
 */
interface PaymentRequestPublisher {
    fun publish(sagaId: UUID, request: PaymentRequestPayload)
}
