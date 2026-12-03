package com.ilyasse.foodordering.order.adapter.persistence.outbox.payment.adapter

import com.ilyasse.foodordering.order.adapter.persistence.outbox.payment.mapper.PaymentOutboxDataAccessMapper
import com.ilyasse.foodordering.order.adapter.persistence.outbox.payment.repository.PaymentOutboxJpaRepository
import com.ilyasse.foodordering.order.application.outbox.payment.PaymentOutboxMessage
import com.ilyasse.foodordering.order.application.port.output.persistence.PaymentOutboxRepository
import com.ilyasse.foodordering.outbox.OutboxStatus
import com.ilyasse.foodordering.saga.SagaStatus
import org.springframework.stereotype.Component
import java.util.UUID

@Component
class PaymentOutboxRepositoryImpl(
    private val jpaRepository: PaymentOutboxJpaRepository,
    private val mapper: PaymentOutboxDataAccessMapper,
) : PaymentOutboxRepository {

    override fun save(message: PaymentOutboxMessage): PaymentOutboxMessage =
        mapper.toMessage(jpaRepository.save(mapper.toEntity(message)))

    override fun findByTypeAndOutboxStatusAndSagaStatus(
        type: String, outboxStatus: OutboxStatus, vararg sagaStatus: SagaStatus
    ): MutableList<PaymentOutboxMessage> =
        jpaRepository.findByTypeAndOutboxStatusAndSagaStatusIn(type, outboxStatus, sagaStatus.toList())
            .mapTo(mutableListOf(), mapper::toMessage)

    override fun findByTypeAndSagaIdAndSagaStatus(
        type: String, sagaId: UUID, vararg sagaStatus: SagaStatus
    ): PaymentOutboxMessage? =
        jpaRepository.findByTypeAndSagaIdAndSagaStatusIn(type, sagaId, sagaStatus.toList())
            ?.let(mapper::toMessage)

    override fun deleteByTypeAndOutboxStatusAndSagaStatus(type: String, outboxStatus: OutboxStatus, vararg sagaStatus: SagaStatus) =
        jpaRepository.deleteByTypeAndOutboxStatusAndSagaStatusIn(type, outboxStatus, sagaStatus.toList())

    override fun claim(type: String, outboxStatus: OutboxStatus, limit: Int, vararg sagaStatus: SagaStatus): List<PaymentOutboxMessage> =
        jpaRepository.claim(type, outboxStatus.name, sagaStatus.map { it.name }, limit).map(mapper::toMessage)
}
