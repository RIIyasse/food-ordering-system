package com.ilyasse.foodordering.order.adapter.persistence.outbox.restaurantapproval.adapter

import com.ilyasse.foodordering.order.adapter.persistence.outbox.restaurantapproval.mapper.RestaurantApprovalOutboxDataAccessMapper
import com.ilyasse.foodordering.order.adapter.persistence.outbox.restaurantapproval.repository.RestaurantApprovalOutboxJpaRepository
import com.ilyasse.foodordering.order.application.outbox.restaurantapproval.RestaurantApprovalOutboxMessage
import com.ilyasse.foodordering.order.application.port.output.persistence.RestaurantApprovalOutboxRepository
import com.ilyasse.foodordering.outbox.OutboxStatus
import com.ilyasse.foodordering.saga.SagaStatus
import org.springframework.stereotype.Component
import java.util.UUID

@Component
class RestaurantApprovalOutboxRepositoryImpl(
    private val jpaRepository: RestaurantApprovalOutboxJpaRepository,
    private val mapper: RestaurantApprovalOutboxDataAccessMapper,
) : RestaurantApprovalOutboxRepository {

    override fun save(message: RestaurantApprovalOutboxMessage): RestaurantApprovalOutboxMessage =
        mapper.toMessage(jpaRepository.save(mapper.toEntity(message)))

    override fun findByTypeAndOutboxStatusAndSagaStatus(
        type: String, outboxStatus: OutboxStatus, vararg sagaStatus: SagaStatus
    ): MutableList<RestaurantApprovalOutboxMessage> =
        jpaRepository.findByTypeAndOutboxStatusAndSagaStatusIn(type, outboxStatus, sagaStatus.toList())
            .mapTo(mutableListOf(), mapper::toMessage)

    override fun findByTypeAndSagaIdAndSagaStatus(
        type: String, sagaId: UUID, vararg sagaStatus: SagaStatus
    ): RestaurantApprovalOutboxMessage? =
        jpaRepository.findByTypeAndSagaIdAndSagaStatusIn(type, sagaId, sagaStatus.toList())
            ?.let(mapper::toMessage)

    override fun deleteByTypeAndOutboxStatusAndSagaStatus(type: String, outboxStatus: OutboxStatus, vararg sagaStatus: SagaStatus) =
        jpaRepository.deleteByTypeAndOutboxStatusAndSagaStatusIn(type, outboxStatus, sagaStatus.toList())

    override fun claim(type: String, outboxStatus: OutboxStatus, limit: Int, vararg sagaStatus: SagaStatus): List<RestaurantApprovalOutboxMessage> =
        jpaRepository.claim(type, outboxStatus.name, sagaStatus.map { it.name }, limit).map(mapper::toMessage)
}
