package com.ilyasse.foodordering.restaurant.adapter.persistence.outbox.order.adapter

import com.ilyasse.foodordering.outbox.OutboxStatus
import com.ilyasse.foodordering.restaurant.adapter.persistence.outbox.order.mapper.OrderOutboxDataAccessMapper
import com.ilyasse.foodordering.restaurant.adapter.persistence.outbox.order.repository.OrderOutboxJpaRepository
import com.ilyasse.foodordering.restaurant.application.outbox.order.OrderOutboxMessage
import com.ilyasse.foodordering.restaurant.application.port.output.persistence.OrderOutboxRepository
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

    override fun findByTypeAndSagaIdAndOutboxStatus(type: String, sagaId: UUID, outboxStatus: OutboxStatus): OrderOutboxMessage? =
        jpaRepository.findByTypeAndSagaIdAndOutboxStatus(type, sagaId, outboxStatus)?.let(mapper::toMessage)

    override fun findFirstByTypeAndSagaId(type: String, sagaId: UUID): OrderOutboxMessage? =
        jpaRepository.findFirstByTypeAndSagaIdOrderByCreatedAt(type, sagaId)?.let(mapper::toMessage)

    override fun deleteByTypeAndOutboxStatus(type: String, outboxStatus: OutboxStatus) =
        jpaRepository.deleteByTypeAndOutboxStatus(type, outboxStatus)

    override fun claim(type: String, outboxStatus: OutboxStatus, limit: Int): List<OrderOutboxMessage> =
        jpaRepository.claim(type, outboxStatus.name, limit).map(mapper::toMessage)
}
