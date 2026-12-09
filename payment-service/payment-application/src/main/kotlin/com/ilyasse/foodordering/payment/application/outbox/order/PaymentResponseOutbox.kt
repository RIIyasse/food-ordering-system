package com.ilyasse.foodordering.payment.application.outbox.order

import com.ilyasse.foodordering.common.domain.valueobject.PaymentStatus
import java.util.UUID

/**
 * Where the payment use case keeps its responses to order-service and hands them over for sending, in its own
 * transaction. [OrderOutbox] with the relay (`outbox.publisher: relay`), [OrderSagaOutbox] with Debezium.
 */
interface PaymentResponseOutbox {

    /** The response already given to the request with [paymentStatus] of the saga [sagaId], if there is one. */
    fun findResponse(sagaId: UUID, paymentStatus: PaymentStatus): PaymentResponsePayload?

    /** Keeps the new [response] of the saga [sagaId] and sends it once the transaction commits. */
    fun add(sagaId: UUID, response: PaymentResponsePayload)

    /** Sends again a [response] already given: order-service may have missed it. */
    fun resend(sagaId: UUID, response: PaymentResponsePayload)
}
