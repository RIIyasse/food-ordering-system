package com.ilyasse.foodordering.payment.adapter.persistence.outbox.order.repository

import com.ilyasse.foodordering.common.domain.valueobject.PaymentStatus
import com.ilyasse.foodordering.outbox.OutboxStatus
import com.ilyasse.foodordering.payment.adapter.persistence.outbox.order.entity.OrderOutboxEntity
import org.springframework.data.jpa.repository.JpaRepository
import java.util.UUID

interface OrderOutboxJpaRepository : JpaRepository<OrderOutboxEntity, UUID> {

    fun findByTypeAndOutboxStatus(type: String, outboxStatus: OutboxStatus): List<OrderOutboxEntity>

    fun findByTypeAndSagaIdAndPaymentStatusAndOutboxStatus(
        type: String,
        sagaId: UUID,
        paymentStatus: PaymentStatus,
        outboxStatus: OutboxStatus,
    ): OrderOutboxEntity?

    fun deleteByTypeAndOutboxStatus(type: String, outboxStatus: OutboxStatus)
}
