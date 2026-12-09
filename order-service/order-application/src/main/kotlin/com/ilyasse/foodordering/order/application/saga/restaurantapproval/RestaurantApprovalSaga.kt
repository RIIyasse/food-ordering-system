package com.ilyasse.foodordering.order.application.saga.restaurantapproval

import com.ilyasse.foodordering.common.domain.valueobject.OrderStatus
import com.ilyasse.foodordering.order.domain.entity.Order
import com.ilyasse.foodordering.saga.SagaStatus
import java.time.ZonedDateTime
import java.util.UUID

/**
 * The restaurant approval step of a saga: one row of restaurant_approval_saga, updated as the
 * saga moves (ADR-0004, rule 2). The request itself is an event of `outbox_event`. [version] is the optimistic lock.
 */
data class RestaurantApprovalSaga(
    val id: UUID,
    val sagaId: UUID,
    val type: String,
    val sagaStatus: SagaStatus,
    val orderStatus: OrderStatus,
    val createdAt: ZonedDateTime,
    val version: Int = 0,
)

internal fun RestaurantApprovalSaga.updatedWith(order: Order, sagaStatus: SagaStatus) =
    copy(sagaStatus = sagaStatus, orderStatus = order.orderStatus)
