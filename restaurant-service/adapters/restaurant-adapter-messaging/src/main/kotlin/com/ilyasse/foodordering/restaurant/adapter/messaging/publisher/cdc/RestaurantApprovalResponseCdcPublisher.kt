package com.ilyasse.foodordering.restaurant.adapter.messaging.publisher.cdc

import com.ilyasse.foodordering.outbox.OutboxEventWriter
import com.ilyasse.foodordering.restaurant.adapter.messaging.config.RestaurantMessagingConfigData
import com.ilyasse.foodordering.restaurant.adapter.messaging.mapper.toAvro
import com.ilyasse.foodordering.restaurant.application.outbox.order.RestaurantApprovalResponsePayload
import com.ilyasse.foodordering.restaurant.application.port.output.messaging.order.RestaurantApprovalResponsePublisher
import org.springframework.stereotype.Component
import java.util.UUID

/**
 * Records the approval responses in `outbox_event`, for Debezium (ADR-0004): the same topic, key (the saga id) and Avro
 * value order-service reads. The event type is the approval status.
 */
@Component
class RestaurantApprovalResponseCdcPublisher(
    private val restaurantMessagingConfigData: RestaurantMessagingConfigData,
    private val outboxEventWriter: OutboxEventWriter,
) : RestaurantApprovalResponsePublisher {

    override fun publish(sagaId: UUID, response: RestaurantApprovalResponsePayload) = outboxEventWriter.write(
        aggregateType = restaurantMessagingConfigData.restaurantApprovalResponseTopicName,
        aggregateId = sagaId.toString(),
        type = response.orderApprovalStatus.name,
        record = response.toAvro(sagaId),
    )
}
