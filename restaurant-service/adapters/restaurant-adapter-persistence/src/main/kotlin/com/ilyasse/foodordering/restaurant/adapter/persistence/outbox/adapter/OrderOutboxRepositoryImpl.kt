package com.ilyasse.foodordering.restaurant.adapter.persistence.outbox.adapter

import com.ilyasse.foodordering.outbox.OutboxStatus
import com.ilyasse.foodordering.restaurant.adapter.persistence.outbox.mapper.OrderOutboxDataAccessMapper
import com.ilyasse.foodordering.restaurant.adapter.persistence.outbox.repository.OrderOutboxJpaRepository
import com.ilyasse.foodordering.restaurant.application.outbox.model.OrderOutboxMessage
import com.ilyasse.foodordering.restaurant.application.port.output.persistence.OrderOutboxRepository
import org.springframework.stereotype.Component
import java.util.UUID

@Component
class OrderOutboxRepositoryImpl(
    private val orderOutboxJpaRepository: OrderOutboxJpaRepository,
    private val orderOutboxDataAccessMapper: OrderOutboxDataAccessMapper,
) : OrderOutboxRepository {

    override fun save(orderOutboxMessage: OrderOutboxMessage): OrderOutboxMessage =
        orderOutboxDataAccessMapper.orderOutboxEntityToOrderOutboxMessage(
            orderOutboxJpaRepository.save(orderOutboxDataAccessMapper.orderOutboxMessageToOutboxEntity(orderOutboxMessage)),
        )

    override fun findByTypeAndOutboxStatus(type: String, outboxStatus: OutboxStatus): List<OrderOutboxMessage> =
        orderOutboxJpaRepository.findByTypeAndOutboxStatus(type, outboxStatus)
            .map(orderOutboxDataAccessMapper::orderOutboxEntityToOrderOutboxMessage)

    override fun findByTypeAndSagaIdAndOutboxStatus(type: String, sagaId: UUID, outboxStatus: OutboxStatus): OrderOutboxMessage? =
        orderOutboxJpaRepository.findByTypeAndSagaIdAndOutboxStatus(type, sagaId, outboxStatus)
            ?.let(orderOutboxDataAccessMapper::orderOutboxEntityToOrderOutboxMessage)

    override fun deleteByTypeAndOutboxStatus(type: String, outboxStatus: OutboxStatus) =
        orderOutboxJpaRepository.deleteByTypeAndOutboxStatus(type, outboxStatus)
}
