package com.ilyasse.foodordering.payment.adapter.persistence.payment.repository

import com.ilyasse.foodordering.payment.adapter.persistence.payment.entity.PaymentEntity
import org.springframework.data.jpa.repository.JpaRepository
import java.util.UUID

interface PaymentJpaRepository : JpaRepository<PaymentEntity, UUID> {
    fun findByOrderId(orderId: UUID): PaymentEntity?
}
