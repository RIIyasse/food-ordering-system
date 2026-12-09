package com.ilyasse.foodordering.restaurant.application.saga

import com.ilyasse.foodordering.common.domain.valueobject.OrderApprovalStatus
import com.ilyasse.foodordering.restaurant.application.outbox.order.RestaurantApprovalResponsePayload
import java.util.UUID
import kotlin.time.Instant

/**
 * The response restaurant-service gave to the approval request of the order saga [sagaId] (ADR-0004, rule 2): one per
 * saga, which has one approval step. It is saga state, not a message: Debezium sends the message, written to
 * `outbox_event` with it.
 */
data class OrderSaga(
    val id: UUID,
    val sagaId: UUID,
    val type: String,
    val approvalStatus: OrderApprovalStatus,
    val response: RestaurantApprovalResponsePayload,
    val createdAt: Instant,
    val version: Int = 0,
)
