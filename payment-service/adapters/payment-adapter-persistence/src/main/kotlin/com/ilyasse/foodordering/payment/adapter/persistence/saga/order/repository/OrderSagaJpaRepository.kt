package com.ilyasse.foodordering.payment.adapter.persistence.saga.order.repository

import com.ilyasse.foodordering.common.domain.valueobject.PaymentStatus
import com.ilyasse.foodordering.payment.adapter.persistence.saga.order.entity.OrderSagaEntity
import org.springframework.data.jpa.repository.JpaRepository
import java.util.UUID

interface OrderSagaJpaRepository : JpaRepository<OrderSagaEntity, UUID> {
    fun findByTypeAndSagaIdAndPaymentStatus(type: String, sagaId: UUID, paymentStatus: PaymentStatus): OrderSagaEntity?
}
