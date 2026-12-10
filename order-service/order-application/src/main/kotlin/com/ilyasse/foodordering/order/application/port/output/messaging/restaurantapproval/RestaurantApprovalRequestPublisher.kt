package com.ilyasse.foodordering.order.application.port.output.messaging.restaurantapproval

import com.ilyasse.foodordering.order.application.outbox.restaurantapproval.RestaurantApprovalRequestPayload
import java.util.UUID

/**
 * Output port: publishes a restaurant approval request in the caller's transaction, to be sent once it commits
 * (`outbox_event`, read by Debezium).
 */
interface RestaurantApprovalRequestPublisher {
    fun publish(sagaId: UUID, request: RestaurantApprovalRequestPayload)
}
