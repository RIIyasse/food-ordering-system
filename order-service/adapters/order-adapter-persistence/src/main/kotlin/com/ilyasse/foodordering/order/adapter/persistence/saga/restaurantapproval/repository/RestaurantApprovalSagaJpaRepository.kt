package com.ilyasse.foodordering.order.adapter.persistence.saga.restaurantapproval.repository

import com.ilyasse.foodordering.order.adapter.persistence.saga.restaurantapproval.entity.RestaurantApprovalSagaEntity
import org.springframework.data.jpa.repository.JpaRepository
import java.util.UUID

interface RestaurantApprovalSagaJpaRepository : JpaRepository<RestaurantApprovalSagaEntity, UUID> {
    // The unique index on (type, saga_id): one row per saga.
    fun findByTypeAndSagaId(type: String, sagaId: UUID): RestaurantApprovalSagaEntity?
}
