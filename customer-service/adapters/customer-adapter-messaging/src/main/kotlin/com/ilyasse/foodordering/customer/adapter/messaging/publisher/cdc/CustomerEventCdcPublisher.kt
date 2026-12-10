package com.ilyasse.foodordering.customer.adapter.messaging.publisher.cdc

import com.ilyasse.foodordering.customer.adapter.messaging.config.CustomerMessagingConfigData
import com.ilyasse.foodordering.customer.adapter.messaging.mapper.toAvro
import com.ilyasse.foodordering.customer.application.outbox.CustomerEventPayload
import com.ilyasse.foodordering.customer.application.port.output.messaging.CustomerEventPublisher
import com.ilyasse.foodordering.outbox.OutboxEventWriter
import org.springframework.stereotype.Component

/**
 * Records the customer events in `outbox_event`, for Debezium to send (ADR-0004): topic `customer`, the customer id as
 * key, the Avro value. The event type is what happened: CREATED, UPDATED or DELETED.
 */
@Component
class CustomerEventCdcPublisher(
    private val customerMessagingConfigData: CustomerMessagingConfigData,
    private val outboxEventWriter: OutboxEventWriter,
) : CustomerEventPublisher {

    override fun publish(payload: CustomerEventPayload) = outboxEventWriter.write(
        aggregateType = customerMessagingConfigData.customerTopicName,
        aggregateId = payload.customerId.toString(),
        type = payload.eventType.name,
        record = payload.toAvro(),
    )
}
