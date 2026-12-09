package com.ilyasse.foodordering.payment.adapter.messaging.publisher.cdc

import com.ilyasse.foodordering.outbox.ConditionalOnOutboxCdc
import com.ilyasse.foodordering.outbox.OutboxEventWriter
import com.ilyasse.foodordering.payment.adapter.messaging.config.PaymentMessagingConfigData
import com.ilyasse.foodordering.payment.adapter.messaging.mapper.toAvro
import com.ilyasse.foodordering.payment.application.outbox.order.PaymentResponsePayload
import com.ilyasse.foodordering.payment.application.port.output.messaging.order.PaymentResponseRecorder
import org.springframework.stereotype.Component
import java.util.UUID

/**
 * Records the payment responses in `outbox_event`, for Debezium (ADR-0004): the same topic, key (the saga id) and Avro
 * value as the relay's. The event type is the payment status.
 */
@Component
@ConditionalOnOutboxCdc
class PaymentResponseCdcRecorder(
    private val paymentMessagingConfigData: PaymentMessagingConfigData,
    private val outboxEventWriter: OutboxEventWriter,
) : PaymentResponseRecorder {

    override fun record(sagaId: UUID, response: PaymentResponsePayload) = outboxEventWriter.write(
        aggregateType = paymentMessagingConfigData.paymentResponseTopicName,
        aggregateId = sagaId.toString(),
        type = response.paymentStatus.name,
        record = response.toAvro(sagaId),
    )
}
