package com.ilyasse.foodordering.order.application.port

import com.ilyasse.foodordering.order.application.saga.restaurantapproval.RestaurantApprovalRequestPayload
import java.util.UUID

/**
 * Output port: publishes a restaurant approval request in the caller's transaction, to be sent once it commits
 * (`outbox_event`, read by Debezium).
 */
interface RestaurantApprovalRequestPublisher {
    fun publish(sagaId: UUID, request: RestaurantApprovalRequestPayload)
}
