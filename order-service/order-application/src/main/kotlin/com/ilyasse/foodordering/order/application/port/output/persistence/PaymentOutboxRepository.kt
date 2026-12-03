package com.ilyasse.foodordering.order.application.port.output.persistence

import com.ilyasse.foodordering.order.application.outbox.payment.PaymentOutboxMessage
import com.ilyasse.foodordering.outbox.OutboxStatus
import com.ilyasse.foodordering.saga.SagaStatus
import java.util.*


interface PaymentOutboxRepository {

    fun save(paymentOutboxMessage: PaymentOutboxMessage): PaymentOutboxMessage

    fun findByTypeAndOutboxStatusAndSagaStatus(type: String, outboxStatus: OutboxStatus, vararg sagaStatus: SagaStatus): MutableList<PaymentOutboxMessage>

    fun findByTypeAndSagaIdAndSagaStatus(type: String, sagaId: UUID, vararg sagaStatus: SagaStatus): PaymentOutboxMessage?

    fun deleteByTypeAndOutboxStatusAndSagaStatus(type: String, outboxStatus: OutboxStatus, vararg sagaStatus: SagaStatus)

    /**
     * Locks and returns, oldest first, at most [limit] rows of [type] with [outboxStatus] and one of [sagaStatus], skipping the rows another transaction holds.
     * Call it in a transaction: the locks last until it ends.
     */
    fun claim(type: String, outboxStatus: OutboxStatus, limit: Int, vararg sagaStatus: SagaStatus): List<PaymentOutboxMessage>

}