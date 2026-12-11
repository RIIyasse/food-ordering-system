package com.ilyasse.foodordering.order.adapter.persistence.saga.payment

import com.ilyasse.foodordering.order.application.port.PaymentSagaRepository
import com.ilyasse.foodordering.order.application.saga.payment.PaymentSaga

import org.springframework.stereotype.Component
import java.util.UUID

@Component
class PaymentSagaRepositoryImpl(
    private val jpaRepository: PaymentSagaJpaRepository,
    private val mapper: PaymentSagaDataAccessMapper,
) : PaymentSagaRepository {

    override fun save(paymentSaga: PaymentSaga): PaymentSaga =
        mapper.toPaymentSaga(jpaRepository.save(mapper.toEntity(paymentSaga)))

    override fun findByTypeAndSagaId(type: String, sagaId: UUID): PaymentSaga? =
        jpaRepository.findByTypeAndSagaId(type, sagaId)?.let(mapper::toPaymentSaga)
}
