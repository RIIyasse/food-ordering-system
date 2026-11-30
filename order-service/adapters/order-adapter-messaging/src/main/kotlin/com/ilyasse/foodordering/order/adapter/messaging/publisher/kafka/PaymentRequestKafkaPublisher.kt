package com.ilyasse.foodordering.order.adapter.messaging.publisher.kafka

import com.ilyasse.foodordering.kafka.order.avro.model.PaymentRequestAvroModel
import com.ilyasse.foodordering.kafka.producer.service.KafkaProducer
import com.ilyasse.foodordering.order.adapter.messaging.config.OrderMessagingConfigData
import com.ilyasse.foodordering.order.adapter.messaging.mapper.toAvro
import com.ilyasse.foodordering.order.application.outbox.OutboxPayloadSerializer
import com.ilyasse.foodordering.order.application.outbox.payment.PaymentOutboxMessage
import com.ilyasse.foodordering.order.application.outbox.payment.PaymentRequestPayload
import com.ilyasse.foodordering.order.application.port.output.messaging.payment.PaymentRequestPublisher
import com.ilyasse.foodordering.outbox.OutboxStatus
import org.springframework.stereotype.Component
import java.util.function.BiConsumer

/** Sends the payment requests (pay or refund) of the payment outbox to the payment-request topic. */
@Component
class PaymentRequestKafkaPublisher(
    private val orderMessagingConfigData: OrderMessagingConfigData,
    private val kafkaProducer: KafkaProducer<String, PaymentRequestAvroModel>,
    private val outboxPayloadSerializer: OutboxPayloadSerializer,
) : PaymentRequestPublisher {

    override fun publish(
        paymentOutboxMessage: PaymentOutboxMessage,
        outboxCallback: BiConsumer<PaymentOutboxMessage, OutboxStatus>,
    ) = kafkaProducer.sendOutboxMessage(
        topicName = orderMessagingConfigData.paymentRequestTopicName,
        sagaId = paymentOutboxMessage.sagaId,
        onResult = { status -> outboxCallback.accept(paymentOutboxMessage, status) },
    ) {
        outboxPayloadSerializer
            .deserialize(paymentOutboxMessage.payload, PaymentRequestPayload::class.java)
            .toAvro(paymentOutboxMessage.sagaId)
    }
}
