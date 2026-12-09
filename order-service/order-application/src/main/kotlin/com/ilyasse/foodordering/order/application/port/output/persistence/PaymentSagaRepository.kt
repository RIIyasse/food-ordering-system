package com.ilyasse.foodordering.order.application.port.output.persistence

import com.ilyasse.foodordering.order.application.saga.payment.PaymentSaga
import java.util.UUID

interface PaymentSagaRepository {
    /** Fails on the unique index (type, saga_id) for a second row of one saga, and on the version for a stale copy. */
    fun save(paymentSaga: PaymentSaga): PaymentSaga
    fun findByTypeAndSagaId(type: String, sagaId: UUID): PaymentSaga?
}
