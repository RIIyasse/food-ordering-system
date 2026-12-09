package com.ilyasse.foodordering.payment.application.saga

import com.ilyasse.foodordering.common.domain.valueobject.PaymentStatus
import com.ilyasse.foodordering.payment.application.outbox.order.PaymentResponsePayload
import java.util.UUID
import kotlin.time.Instant

/**
 * The response payment-service gave to one request of the order saga [sagaId] (ADR-0004, rule 2): one per saga and
 * [paymentStatus]. It is saga state, not a message: Debezium sends the message, written to `outbox_event` with it.
 */
data class OrderSaga(
    val id: UUID,
    val sagaId: UUID,
    val type: String,
    val paymentStatus: PaymentStatus,
    val response: PaymentResponsePayload,
    val createdAt: Instant,
    val version: Int = 0,
)
