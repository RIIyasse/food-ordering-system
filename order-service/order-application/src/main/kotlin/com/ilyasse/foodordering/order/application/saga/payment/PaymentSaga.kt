package com.ilyasse.foodordering.order.application.saga.payment

import com.ilyasse.foodordering.common.domain.valueobject.OrderStatus
import com.ilyasse.foodordering.order.domain.entity.Order
import com.ilyasse.foodordering.saga.SagaStatus
import java.time.ZonedDateTime
import java.util.UUID

/**
 * The payment step of a saga: one row of payment_saga, updated as the saga moves (ADR-0004,
 * rule 2). The requests themselves are events of `outbox_event`. [version] is the optimistic lock.
 */
data class PaymentSaga(
    val id: UUID,
    val sagaId: UUID,
    val type: String,
    val sagaStatus: SagaStatus,
    val orderStatus: OrderStatus,
    val createdAt: ZonedDateTime,
    val version: Int = 0,
)

internal fun PaymentSaga.updatedWith(order: Order, sagaStatus: SagaStatus) =
    copy(sagaStatus = sagaStatus, orderStatus = order.orderStatus)
