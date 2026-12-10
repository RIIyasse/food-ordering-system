package com.ilyasse.foodordering.payment.adapter.messaging.publisher.cdc

import com.ilyasse.foodordering.outbox.OutboxEventWriter
import com.ilyasse.foodordering.payment.adapter.messaging.config.PaymentMessagingConfigData
import com.ilyasse.foodordering.payment.adapter.messaging.mapper.toAvro
import com.ilyasse.foodordering.payment.application.outbox.order.PaymentResponsePayload
import com.ilyasse.foodordering.payment.application.port.output.messaging.order.PaymentResponsePublisher
import org.springframework.stereotype.Component
import java.util.UUID

/**
 * Records the payment responses in `outbox_event`, for Debezium to send (ADR-0004): topic `payment-response`, the saga
 * id as key, the Avro value. The event type is the payment status.
 */
@Component
class PaymentResponseCdcPublisher(
    private val paymentMessagingConfigData: PaymentMessagingConfigData,
    private val outboxEventWriter: OutboxEventWriter,
) : PaymentResponsePublisher {

    override fun publish(sagaId: UUID, response: PaymentResponsePayload) = outboxEventWriter.write(
        aggregateType = paymentMessagingConfigData.paymentResponseTopicName,
        aggregateId = sagaId.toString(),
        type = response.paymentStatus.name,
        record = response.toAvro(sagaId),
    )
}
