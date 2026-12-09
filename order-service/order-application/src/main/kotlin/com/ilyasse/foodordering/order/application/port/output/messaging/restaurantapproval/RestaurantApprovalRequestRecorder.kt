package com.ilyasse.foodordering.order.application.port.output.messaging.restaurantapproval

import com.ilyasse.foodordering.order.application.outbox.restaurantapproval.RestaurantApprovalRequestPayload
import java.util.UUID

/**
 * Output port: records a restaurant approval request in the caller's transaction, to be sent once it commits
 * (`outbox_event`, read by Debezium).
 */
interface RestaurantApprovalRequestRecorder {
    fun record(sagaId: UUID, request: RestaurantApprovalRequestPayload)
}
