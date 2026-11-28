package com.ilyasse.foodordering.payment.adapter.messaging.publisher.kafka

import com.ilyasse.foodordering.kafka.order.avro.model.PaymentResponseAvroModel
import com.ilyasse.foodordering.kafka.producer.service.KafkaProducer
import com.ilyasse.foodordering.kafka.producer.whenComplete
import com.ilyasse.foodordering.outbox.OutboxStatus
import com.ilyasse.foodordering.payment.adapter.messaging.config.PaymentMessagingConfigData
import com.ilyasse.foodordering.payment.adapter.messaging.mapper.PaymentMessagingDataMapper
import com.ilyasse.foodordering.payment.application.outbox.model.OrderOutboxMessage
import com.ilyasse.foodordering.payment.application.port.output.messaging.PaymentResponseMessagePublisher
import org.slf4j.LoggerFactory
import org.springframework.kafka.support.SendResult
import org.springframework.stereotype.Component

@Component
class PaymentEventKafkaPublisher(
    private val paymentMessagingDataMapper: PaymentMessagingDataMapper,
    private val paymentMessagingConfigData: PaymentMessagingConfigData,
    private val kafkaProducer: KafkaProducer<String, PaymentResponseAvroModel>,
) : PaymentResponseMessagePublisher {

    private val logger = LoggerFactory.getLogger(PaymentEventKafkaPublisher::class.java)

    override fun publish(
        orderOutboxMessage: OrderOutboxMessage,
        outboxCallback: (OrderOutboxMessage, OutboxStatus) -> Unit,
    ) {
        val orderEventPayload = orderOutboxMessage.payload
        val sagaId = orderOutboxMessage.sagaId.toString()
        val topicName = paymentMessagingConfigData.paymentResponseTopicName
        logger.info("Received OrderOutboxMessage for order id: {} and saga id: {}", orderEventPayload.orderId, sagaId)

        try {
            val paymentResponseAvroModel = paymentMessagingDataMapper
                .orderEventPayloadToPaymentResponseAvroModel(orderOutboxMessage.sagaId, orderEventPayload)

            kafkaProducer.send(topicName, sagaId, paymentResponseAvroModel)
                .whenComplete(
                    onSuccess = { result ->
                        logSuccess(result, orderEventPayload.orderId.toString())
                        outboxCallback(orderOutboxMessage, OutboxStatus.COMPLETED)
                    },
                    onFailure = { throwable ->
                        logger.error(
                            "Error while sending PaymentResponseAvroModel with message: {} and outbox type: {} to topic {}",
                            paymentResponseAvroModel, orderOutboxMessage.javaClass.name, topicName, throwable,
                        )
                        outboxCallback(orderOutboxMessage, OutboxStatus.FAILED)
                    },
                )
            logger.info(
                "PaymentResponseAvroModel sent to kafka for order id: {} and saga id: {}",
                paymentResponseAvroModel.orderId, sagaId,
            )
        } catch (e: Exception) {
            // The message stays STARTED in the outbox: the scheduler sends it again on its next run.
            logger.error(
                "Error while sending PaymentResponseAvroModel message to kafka with order id: {} and saga id: {}, error: {}",
                orderEventPayload.orderId, sagaId, e.message,
            )
        }
    }

    private fun logSuccess(result: SendResult<String, PaymentResponseAvroModel>, orderId: String) {
        val metadata = result.recordMetadata
        logger.info(
            "Received successful response from Kafka for order id: {} Topic: {} Partition: {} Offset: {} Timestamp: {}",
            orderId, metadata.topic(), metadata.partition(), metadata.offset(), metadata.timestamp(),
        )
    }
}
