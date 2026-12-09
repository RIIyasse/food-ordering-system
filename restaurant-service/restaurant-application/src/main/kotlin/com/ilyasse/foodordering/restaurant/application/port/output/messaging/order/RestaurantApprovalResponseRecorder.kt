package com.ilyasse.foodordering.restaurant.application.port.output.messaging.order

import com.ilyasse.foodordering.restaurant.application.outbox.order.RestaurantApprovalResponsePayload
import java.util.UUID

/**
 * Output port: records an approval response for order-service in the caller's transaction, to be sent once it commits
 * (`outbox_event`, read by Debezium). Exists only with `outbox.publisher: cdc` or `cdc-drain`.
 */
interface RestaurantApprovalResponseRecorder {
    fun record(sagaId: UUID, response: RestaurantApprovalResponsePayload)
}
