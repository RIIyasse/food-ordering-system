package com.ilyasse.foodordering.order.adapter.persistence.saga.payment.repository

import com.ilyasse.foodordering.order.adapter.persistence.saga.payment.entity.PaymentSagaEntity
import org.springframework.data.jpa.repository.JpaRepository
import java.util.UUID

interface PaymentSagaJpaRepository : JpaRepository<PaymentSagaEntity, UUID> {
    // The unique index on (type, saga_id): one row per saga.
    fun findByTypeAndSagaId(type: String, sagaId: UUID): PaymentSagaEntity?
}
