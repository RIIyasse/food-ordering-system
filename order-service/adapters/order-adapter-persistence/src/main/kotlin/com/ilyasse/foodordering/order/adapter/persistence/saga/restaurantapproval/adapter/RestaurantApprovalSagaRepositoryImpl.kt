package com.ilyasse.foodordering.order.adapter.persistence.saga.restaurantapproval.adapter

import com.ilyasse.foodordering.order.application.port.output.persistence.RestaurantApprovalSagaRepository
import com.ilyasse.foodordering.order.application.saga.restaurantapproval.RestaurantApprovalSaga
import com.ilyasse.foodordering.order.adapter.persistence.saga.restaurantapproval.mapper.RestaurantApprovalSagaDataAccessMapper
import com.ilyasse.foodordering.order.adapter.persistence.saga.restaurantapproval.repository.RestaurantApprovalSagaJpaRepository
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
