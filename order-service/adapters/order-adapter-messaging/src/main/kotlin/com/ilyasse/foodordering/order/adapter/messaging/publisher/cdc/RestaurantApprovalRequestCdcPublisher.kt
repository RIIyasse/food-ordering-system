package com.ilyasse.foodordering.order.adapter.messaging.publisher.cdc

import com.ilyasse.foodordering.order.adapter.messaging.config.OrderMessagingConfigData
import com.ilyasse.foodordering.order.adapter.messaging.mapper.toAvro
import com.ilyasse.foodordering.order.application.outbox.restaurantapproval.RestaurantApprovalRequestPayload
import com.ilyasse.foodordering.order.application.port.output.messaging.restaurantapproval.RestaurantApprovalRequestPublisher
import com.ilyasse.foodordering.outbox.OutboxEventWriter
import org.springframework.stereotype.Component
import java.util.UUID

/**
 * Records the restaurant approval requests in `outbox_event`, for Debezium (ADR-0004): the same topic, key (the saga
 * id) and Avro value restaurant-service reads. The event type is the request's status: PAID.
 */
@Component
class RestaurantApprovalRequestCdcPublisher(
    private val orderMessagingConfigData: OrderMessagingConfigData,
    private val outboxEventWriter: OutboxEventWriter,
) : RestaurantApprovalRequestPublisher {

    override fun publish(sagaId: UUID, request: RestaurantApprovalRequestPayload) = outboxEventWriter.write(
        aggregateType = orderMessagingConfigData.restaurantApprovalRequestTopicName,
        aggregateId = sagaId.toString(),
        type = request.restaurantOrderStatus,
        record = request.toAvro(sagaId),
    )
}
