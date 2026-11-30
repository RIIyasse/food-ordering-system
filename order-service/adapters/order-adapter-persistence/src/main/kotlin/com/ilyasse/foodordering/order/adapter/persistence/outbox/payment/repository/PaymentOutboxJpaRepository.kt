package com.ilyasse.foodordering.order.adapter.persistence.outbox.payment.repository

import com.ilyasse.foodordering.order.adapter.persistence.outbox.payment.entity.PaymentOutboxEntity
import com.ilyasse.foodordering.outbox.OutboxStatus
import com.ilyasse.foodordering.saga.SagaStatus
import org.springframework.data.jpa.repository.JpaRepository
import java.util.UUID

interface PaymentOutboxJpaRepository : JpaRepository<PaymentOutboxEntity, UUID> {

    fun findByTypeAndOutboxStatusAndSagaStatusIn(
        type: String, outboxStatus: OutboxStatus, sagaStatus: Collection<SagaStatus>
    ): List<PaymentOutboxEntity>

    // The unique index on (type, saga_id, saga_status) allows one row per status, and a saga has a single row
    // per outbox table, so at most one row matches.
    fun findByTypeAndSagaIdAndSagaStatusIn(
        type: String, sagaId: UUID, sagaStatus: Collection<SagaStatus>
    ): PaymentOutboxEntity?

    fun deleteByTypeAndOutboxStatusAndSagaStatusIn(type: String, outboxStatus: OutboxStatus, sagaStatus: Collection<SagaStatus>)
}
