package com.ilyasse.foodordering.order.application.port.output.messaging.payment

import com.ilyasse.foodordering.order.application.outbox.payment.PaymentRequestPayload
import java.util.UUID

/**
 * Output port: records a payment request (pay or refund) in the caller's transaction, to be sent once it commits
 * (`outbox_event`, read by Debezium).
 */
interface PaymentRequestRecorder {
    fun record(sagaId: UUID, request: PaymentRequestPayload)
}
