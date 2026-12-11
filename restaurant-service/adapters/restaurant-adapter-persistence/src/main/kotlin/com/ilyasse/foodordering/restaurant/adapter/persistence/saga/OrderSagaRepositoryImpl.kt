package com.ilyasse.foodordering.restaurant.adapter.persistence.saga

import com.ilyasse.foodordering.restaurant.application.port.OrderSagaRepository
import com.ilyasse.foodordering.restaurant.application.saga.OrderSaga
import org.springframework.stereotype.Component
import java.util.UUID

@Component
class OrderSagaRepositoryImpl(
    private val jpaRepository: OrderSagaJpaRepository,
    private val mapper: OrderSagaDataAccessMapper,
) : OrderSagaRepository {

    override fun save(orderSaga: OrderSaga): OrderSaga =
        mapper.toOrderSaga(jpaRepository.save(mapper.toEntity(orderSaga)))

    override fun findByTypeAndSagaId(type: String, sagaId: UUID): OrderSaga? =
        jpaRepository.findByTypeAndSagaId(type, sagaId)?.let(mapper::toOrderSaga)
}
