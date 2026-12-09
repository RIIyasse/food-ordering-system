package com.ilyasse.foodordering.payment.application.port.output.persistence

import com.ilyasse.foodordering.common.domain.valueobject.PaymentStatus
import com.ilyasse.foodordering.payment.application.saga.OrderSaga
import java.util.UUID

interface OrderSagaRepository {
    /** Fails on the unique index (type, saga_id, payment_status) when the saga already has this response. */
    fun save(orderSaga: OrderSaga): OrderSaga
    fun findByTypeAndSagaIdAndPaymentStatus(type: String, sagaId: UUID, paymentStatus: PaymentStatus): OrderSaga?
}
