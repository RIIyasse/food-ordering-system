package com.ilyasse.foodordering.order.adapter.persistence.saga.payment.mapper

import com.ilyasse.foodordering.order.application.saga.payment.PaymentSaga
import com.ilyasse.foodordering.order.adapter.persistence.saga.payment.entity.PaymentSagaEntity
import org.springframework.stereotype.Component

@Component
class PaymentSagaDataAccessMapper {

    fun toEntity(paymentSaga: PaymentSaga): PaymentSagaEntity = PaymentSagaEntity(
        id = paymentSaga.id,
        sagaId = paymentSaga.sagaId,
        type = paymentSaga.type,
        sagaStatus = paymentSaga.sagaStatus,
        orderStatus = paymentSaga.orderStatus,
        createdAt = paymentSaga.createdAt,
        version = paymentSaga.version,
    )

    fun toPaymentSaga(entity: PaymentSagaEntity): PaymentSaga = PaymentSaga(
        id = entity.id,
        sagaId = entity.sagaId,
        type = entity.type,
        sagaStatus = entity.sagaStatus,
        orderStatus = entity.orderStatus,
        createdAt = entity.createdAt,
        version = entity.version,
    )
}
