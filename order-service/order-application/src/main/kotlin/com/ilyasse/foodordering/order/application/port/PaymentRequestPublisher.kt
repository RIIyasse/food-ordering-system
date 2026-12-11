package com.ilyasse.foodordering.order.application.port

import com.ilyasse.foodordering.order.application.saga.payment.PaymentRequestPayload
import java.util.UUID

/**
 * Output port: publishes a payment request (pay or refund) in the caller's transaction, to be sent once it commits
 * (`outbox_event`, read by Debezium).
 */
interface PaymentRequestPublisher {
    fun publish(sagaId: UUID, request: PaymentRequestPayload)
}
