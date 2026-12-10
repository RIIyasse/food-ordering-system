package com.ilyasse.foodordering.order.adapter.messaging.publisher.cdc

import com.ilyasse.foodordering.order.adapter.messaging.config.OrderMessagingConfigData
import com.ilyasse.foodordering.order.adapter.messaging.mapper.toAvro
import com.ilyasse.foodordering.order.application.outbox.payment.PaymentRequestPayload
import com.ilyasse.foodordering.order.application.port.output.messaging.payment.PaymentRequestPublisher
import com.ilyasse.foodordering.outbox.OutboxEventWriter
import org.springframework.stereotype.Component
import java.util.UUID

/**
 * Records the payment requests (pay or refund) in `outbox_event`, for Debezium (ADR-0004): the same topic, key (the
 * saga id) and Avro value payment-service reads. The event type is the request's status: PENDING (pay) or CANCELLED (refund).
 */
@Component
class PaymentRequestCdcPublisher(
    private val orderMessagingConfigData: OrderMessagingConfigData,
    private val outboxEventWriter: OutboxEventWriter,
) : PaymentRequestPublisher {

    override fun publish(sagaId: UUID, request: PaymentRequestPayload) = outboxEventWriter.write(
        aggregateType = orderMessagingConfigData.paymentRequestTopicName,
        aggregateId = sagaId.toString(),
        type = request.paymentOrderStatus,
        record = request.toAvro(sagaId),
    )
}
