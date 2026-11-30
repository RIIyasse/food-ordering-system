package com.ilyasse.foodordering.payment.adapter.messaging.publisher.kafka

import com.ilyasse.foodordering.kafka.order.avro.model.PaymentResponseAvroModel
import com.ilyasse.foodordering.kafka.producer.service.KafkaProducer
import com.ilyasse.foodordering.outbox.OutboxStatus
import com.ilyasse.foodordering.payment.adapter.messaging.config.PaymentMessagingConfigData
import com.ilyasse.foodordering.payment.adapter.messaging.mapper.toAvro
import com.ilyasse.foodordering.payment.application.outbox.order.OrderOutboxMessage
import com.ilyasse.foodordering.payment.application.port.output.messaging.order.PaymentResponsePublisher
import org.springframework.stereotype.Component

/** Sends the payment responses of the order outbox to the payment-response topic. */
@Component
class PaymentResponseKafkaPublisher(
    private val paymentMessagingConfigData: PaymentMessagingConfigData,
    private val kafkaProducer: KafkaProducer<String, PaymentResponseAvroModel>,
) : PaymentResponsePublisher {

    override fun publish(
        orderOutboxMessage: OrderOutboxMessage,
        outboxCallback: (OrderOutboxMessage, OutboxStatus) -> Unit,
    ) = kafkaProducer.sendOutboxMessage(
        topicName = paymentMessagingConfigData.paymentResponseTopicName,
        sagaId = orderOutboxMessage.sagaId,
        onResult = { status -> outboxCallback(orderOutboxMessage, status) },
    ) {
        orderOutboxMessage.payload.toAvro(orderOutboxMessage.sagaId)
    }
}
