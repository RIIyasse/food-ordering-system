package com.ilyasse.foodordering.payment.application.port.output.persistence

import com.ilyasse.foodordering.common.domain.valueobject.PaymentStatus
import com.ilyasse.foodordering.outbox.OutboxStatus
import com.ilyasse.foodordering.payment.application.outbox.model.OrderOutboxMessage
import java.util.UUID

interface OrderOutboxRepository {
    fun save(orderOutboxMessage: OrderOutboxMessage): OrderOutboxMessage
    fun findByTypeAndOutboxStatus(type: String, outboxStatus: OutboxStatus): List<OrderOutboxMessage>
    fun findByTypeAndSagaIdAndPaymentStatusAndOutboxStatus(
        type: String,
        sagaId: UUID,
        paymentStatus: PaymentStatus,
        outboxStatus: OutboxStatus,
    ): OrderOutboxMessage?
    fun deleteByTypeAndOutboxStatus(type: String, outboxStatus: OutboxStatus)
}
