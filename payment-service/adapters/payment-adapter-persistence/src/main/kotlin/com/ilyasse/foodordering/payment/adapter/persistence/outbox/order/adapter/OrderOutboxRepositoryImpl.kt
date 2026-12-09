package com.ilyasse.foodordering.payment.adapter.persistence.outbox.order.adapter

import com.ilyasse.foodordering.common.domain.valueobject.PaymentStatus
import com.ilyasse.foodordering.outbox.OutboxStatus
import com.ilyasse.foodordering.payment.adapter.persistence.outbox.order.mapper.OrderOutboxDataAccessMapper
import com.ilyasse.foodordering.payment.adapter.persistence.outbox.order.repository.OrderOutboxJpaRepository
import com.ilyasse.foodordering.payment.application.outbox.order.OrderOutboxMessage
import com.ilyasse.foodordering.payment.application.port.output.persistence.OrderOutboxRepository
import org.springframework.stereotype.Component
import java.util.UUID

@Component
class OrderOutboxRepositoryImpl(
    private val jpaRepository: OrderOutboxJpaRepository,
    private val mapper: OrderOutboxDataAccessMapper,
) : OrderOutboxRepository {

    override fun save(orderOutboxMessage: OrderOutboxMessage): OrderOutboxMessage =
        mapper.toMessage(jpaRepository.save(mapper.toEntity(orderOutboxMessage)))

    override fun findByTypeAndOutboxStatus(type: String, outboxStatus: OutboxStatus): List<OrderOutboxMessage> =
        jpaRepository.findByTypeAndOutboxStatus(type, outboxStatus).map(mapper::toMessage)

    override fun findByTypeAndSagaIdAndPaymentStatusAndOutboxStatus(
        type: String,
        sagaId: UUID,
        paymentStatus: PaymentStatus,
        outboxStatus: OutboxStatus,
    ): OrderOutboxMessage? =
        jpaRepository.findByTypeAndSagaIdAndPaymentStatusAndOutboxStatus(type, sagaId, paymentStatus, outboxStatus)
            ?.let(mapper::toMessage)

    override fun findFirstByTypeAndSagaIdAndPaymentStatus(
        type: String,
        sagaId: UUID,
        paymentStatus: PaymentStatus,
    ): OrderOutboxMessage? =
        jpaRepository.findFirstByTypeAndSagaIdAndPaymentStatusOrderByCreatedAt(type, sagaId, paymentStatus)
            ?.let(mapper::toMessage)

    override fun deleteByTypeAndOutboxStatus(type: String, outboxStatus: OutboxStatus) =
        jpaRepository.deleteByTypeAndOutboxStatus(type, outboxStatus)

    override fun claim(type: String, outboxStatus: OutboxStatus, limit: Int): List<OrderOutboxMessage> =
        jpaRepository.claim(type, outboxStatus.name, limit).map(mapper::toMessage)
}
