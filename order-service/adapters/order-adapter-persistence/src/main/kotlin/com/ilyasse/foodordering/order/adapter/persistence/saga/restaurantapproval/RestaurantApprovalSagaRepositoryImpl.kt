package com.ilyasse.foodordering.order.adapter.persistence.saga.restaurantapproval

import com.ilyasse.foodordering.order.application.port.RestaurantApprovalSagaRepository
import com.ilyasse.foodordering.order.application.saga.restaurantapproval.RestaurantApprovalSaga

import org.springframework.stereotype.Component
import java.util.UUID

@Component
class RestaurantApprovalSagaRepositoryImpl(
    private val jpaRepository: RestaurantApprovalSagaJpaRepository,
    private val mapper: RestaurantApprovalSagaDataAccessMapper,
) : RestaurantApprovalSagaRepository {

    override fun save(restaurantApprovalSaga: RestaurantApprovalSaga): RestaurantApprovalSaga =
        mapper.toRestaurantApprovalSaga(jpaRepository.save(mapper.toEntity(restaurantApprovalSaga)))

    override fun findByTypeAndSagaId(type: String, sagaId: UUID): RestaurantApprovalSaga? =
        jpaRepository.findByTypeAndSagaId(type, sagaId)?.let(mapper::toRestaurantApprovalSaga)
}
