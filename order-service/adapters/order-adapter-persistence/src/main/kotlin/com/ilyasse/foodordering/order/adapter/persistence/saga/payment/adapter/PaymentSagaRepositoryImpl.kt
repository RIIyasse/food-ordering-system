package com.ilyasse.foodordering.order.adapter.persistence.saga.payment.adapter

import com.ilyasse.foodordering.order.application.port.output.persistence.PaymentSagaRepository
import com.ilyasse.foodordering.order.application.saga.payment.PaymentSaga
import com.ilyasse.foodordering.order.adapter.persistence.saga.payment.mapper.PaymentSagaDataAccessMapper
import com.ilyasse.foodordering.order.adapter.persistence.saga.payment.repository.PaymentSagaJpaRepository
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
