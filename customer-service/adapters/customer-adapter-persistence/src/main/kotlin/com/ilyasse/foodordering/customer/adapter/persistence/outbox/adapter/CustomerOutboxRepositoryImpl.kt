package com.ilyasse.foodordering.customer.adapter.persistence.outbox.adapter

import com.ilyasse.foodordering.customer.adapter.persistence.outbox.mapper.CustomerOutboxDataAccessMapper
import com.ilyasse.foodordering.customer.adapter.persistence.outbox.repository.CustomerOutboxJpaRepository
import com.ilyasse.foodordering.customer.application.outbox.CustomerOutboxMessage
import com.ilyasse.foodordering.customer.application.port.output.persistence.CustomerOutboxRepository
import com.ilyasse.foodordering.outbox.OutboxStatus
import org.springframework.stereotype.Component

@Component
class CustomerOutboxRepositoryImpl(
    private val jpaRepository: CustomerOutboxJpaRepository,
    private val mapper: CustomerOutboxDataAccessMapper,
) : CustomerOutboxRepository {

    override fun save(customerOutboxMessage: CustomerOutboxMessage): CustomerOutboxMessage =
        mapper.toMessage(jpaRepository.save(mapper.toEntity(customerOutboxMessage)))

    override fun findByOutboxStatus(outboxStatus: OutboxStatus): List<CustomerOutboxMessage> =
        jpaRepository.findByOutboxStatusOrderByCreatedAt(outboxStatus).map(mapper::toMessage)

    override fun deleteByOutboxStatus(outboxStatus: OutboxStatus) = jpaRepository.deleteByOutboxStatus(outboxStatus)

    override fun claim(outboxStatus: OutboxStatus, limit: Int): List<CustomerOutboxMessage> =
        jpaRepository.claim(outboxStatus.name, limit).map(mapper::toMessage)
}
