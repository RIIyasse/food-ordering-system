package com.ilyasse.foodordering.payment.adapter.persistence.outbox.adapter

import com.ilyasse.foodordering.common.domain.valueobject.PaymentStatus
import com.ilyasse.foodordering.outbox.OutboxStatus
import com.ilyasse.foodordering.payment.adapter.persistence.outbox.mapper.OrderOutboxDataAccessMapper
import com.ilyasse.foodordering.payment.adapter.persistence.outbox.repository.OrderOutboxJpaRepository
import com.ilyasse.foodordering.payment.application.outbox.model.OrderOutboxMessage
import com.ilyasse.foodordering.payment.application.port.output.persistence.OrderOutboxRepository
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

    override fun findByTypeAndSagaIdAndPaymentStatusAndOutboxStatus(
        type: String,
        sagaId: UUID,
        paymentStatus: PaymentStatus,
        outboxStatus: OutboxStatus,
    ): OrderOutboxMessage? =
        orderOutboxJpaRepository.findByTypeAndSagaIdAndPaymentStatusAndOutboxStatus(type, sagaId, paymentStatus, outboxStatus)
            ?.let(orderOutboxDataAccessMapper::orderOutboxEntityToOrderOutboxMessage)

    override fun deleteByTypeAndOutboxStatus(type: String, outboxStatus: OutboxStatus) =
        orderOutboxJpaRepository.deleteByTypeAndOutboxStatus(type, outboxStatus)
}
