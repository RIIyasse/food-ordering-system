package com.ilyasse.foodordering.restaurant.adapter.persistence.saga

import org.springframework.data.jpa.repository.JpaRepository
import java.util.UUID

interface OrderSagaJpaRepository : JpaRepository<OrderSagaEntity, UUID> {
    fun findByTypeAndSagaId(type: String, sagaId: UUID): OrderSagaEntity?
}
