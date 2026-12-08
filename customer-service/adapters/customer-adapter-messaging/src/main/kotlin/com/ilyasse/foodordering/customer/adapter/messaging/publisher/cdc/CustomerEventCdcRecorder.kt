package com.ilyasse.foodordering.customer.adapter.messaging.publisher.cdc

import com.ilyasse.foodordering.customer.adapter.messaging.config.CustomerMessagingConfigData
import com.ilyasse.foodordering.customer.adapter.messaging.mapper.toAvro
import com.ilyasse.foodordering.customer.application.outbox.CustomerEventPayload
import com.ilyasse.foodordering.customer.application.port.output.messaging.CustomerEventRecorder
import com.ilyasse.foodordering.outbox.ConditionalOnOutboxCdc
import com.ilyasse.foodordering.outbox.OutboxEventWriter
import org.springframework.context.annotation.Primary
import org.springframework.stereotype.Component

/**
 * Records the customer events in `outbox_event`, for Debezium (ADR-0004): the same topic, key (the customer id) and Avro
 * value as the relay's. @Primary: when it exists, the use cases get it instead of the relay's outbox.
 */
@Component
@Primary
@ConditionalOnOutboxCdc
class CustomerEventCdcRecorder(
    private val customerMessagingConfigData: CustomerMessagingConfigData,
    private val outboxEventWriter: OutboxEventWriter,
) : CustomerEventRecorder {

    override fun record(payload: CustomerEventPayload) = outboxEventWriter.write(
        aggregateType = customerMessagingConfigData.customerTopicName,
        aggregateId = payload.customerId.toString(),
        type = payload.eventType.name,
        record = payload.toAvro(),
    )
}
