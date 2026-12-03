package com.ilyasse.foodordering.order.application.outbox.restaurantapproval

import com.ilyasse.foodordering.common.domain.valueobject.OrderStatus
import com.ilyasse.foodordering.order.domain.entity.Order
import com.ilyasse.foodordering.outbox.OutboxStatus
import com.ilyasse.foodordering.saga.SagaStatus
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.util.UUID

/** One row of the restaurant approval outbox: a [RestaurantApprovalRequestPayload] waiting to be sent to restaurant-service. */
data class RestaurantApprovalOutboxMessage(
    val id: UUID,
    val sagaId: UUID,
    val createdAt: ZonedDateTime,
    var processedAt: ZonedDateTime? = null,
    val type: String,
    val payload: String,
    var sagaStatus: SagaStatus,
    var orderStatus: OrderStatus,
    var outboxStatus: OutboxStatus,
    val version: Int = 0,
    // [attempts] counts the sends tried so far (see OutboxRelayProperties.maxAttempts).
    var attempts: Int = 0,
)

/** Moves the row with the saga: a saga step calls it after it changed the order. */
internal fun RestaurantApprovalOutboxMessage.updatedWith(order: Order, sagaStatus: SagaStatus) = apply {
    this.sagaStatus = sagaStatus
    orderStatus = order.orderStatus
    processedAt = ZonedDateTime.now(ZoneOffset.UTC)
}
