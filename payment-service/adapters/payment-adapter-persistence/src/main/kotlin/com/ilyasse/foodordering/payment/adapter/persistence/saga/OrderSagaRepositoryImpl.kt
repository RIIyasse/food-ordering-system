package com.ilyasse.foodordering.payment.adapter.persistence.saga

import com.ilyasse.foodordering.common.domain.valueobject.PaymentStatus

import com.ilyasse.foodordering.payment.application.port.OrderSagaRepository
import com.ilyasse.foodordering.payment.application.saga.OrderSaga
import org.springframework.stereotype.Component
import java.util.UUID

@Component
class OrderSagaRepositoryImpl(
    private val jpaRepository: OrderSagaJpaRepository,
    private val mapper: OrderSagaDataAccessMapper,
) : OrderSagaRepository {

    override fun save(orderSaga: OrderSaga): OrderSaga =
        mapper.toOrderSaga(jpaRepository.save(mapper.toEntity(orderSaga)))

    override fun findByTypeAndSagaIdAndPaymentStatus(type: String, sagaId: UUID, paymentStatus: PaymentStatus): OrderSaga? =
        jpaRepository.findByTypeAndSagaIdAndPaymentStatus(type, sagaId, paymentStatus)?.let(mapper::toOrderSaga)
}
