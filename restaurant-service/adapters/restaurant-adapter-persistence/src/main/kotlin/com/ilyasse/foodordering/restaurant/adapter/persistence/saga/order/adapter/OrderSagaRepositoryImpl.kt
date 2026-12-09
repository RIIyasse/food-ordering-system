package com.ilyasse.foodordering.restaurant.adapter.persistence.saga.order.adapter

import com.ilyasse.foodordering.restaurant.adapter.persistence.saga.order.mapper.OrderSagaDataAccessMapper
import com.ilyasse.foodordering.restaurant.adapter.persistence.saga.order.repository.OrderSagaJpaRepository
import com.ilyasse.foodordering.restaurant.application.port.output.persistence.OrderSagaRepository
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
