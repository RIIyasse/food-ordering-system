package com.ilyasse.foodordering.order.adapter.messaging.publisher.kafka

import com.ilyasse.foodordering.kafka.order.avro.model.PaymentRequestAvroModel
import com.ilyasse.foodordering.kafka.producer.service.KafkaProducer
import com.ilyasse.foodordering.order.adapter.messaging.config.OrderMessagingConfigData
import com.ilyasse.foodordering.order.application.port.output.messaging.OrderCreatedPaymentRequestMessagePublisher
import com.ilyasse.foodordering.order.domain.event.OrderCreatedEvent
import com.ilyasse.foodordering.order.adapter.messaging.mapper.OrderMessagingDataMapper
import com.ilyasse.foodordering.order.adapter.messaging.whenComplete
import org.slf4j.LoggerFactory
import org.springframework.kafka.support.SendResult
import org.springframework.stereotype.Component

@Component
class CreateOrderKafkaMessagePublisher(
    private val orderMessagingDataMapper: OrderMessagingDataMapper,
    private val orderMessagingConfigData: OrderMessagingConfigData,
    private val kafkaProducer: KafkaProducer<String, PaymentRequestAvroModel>
) : OrderCreatedPaymentRequestMessagePublisher {
    private val logger = LoggerFactory.getLogger(CreateOrderKafkaMessagePublisher::class.java)
    override fun publish(event: com.ilyasse.foodordering.order.domain.event.OrderCreatedEvent) {
        val orderId = event.order.id.value.toString()
        logger.info("Received order created event for id=${orderId}")

        val paymentRequestAvroModel = orderMessagingDataMapper.orderCreatedEventToPaymentRequestAvroModel(event)

        kafkaProducer.send(orderMessagingConfigData.paymentRequestTopicName, orderId, paymentRequestAvroModel)
            .whenComplete (
                onSuccess = { result -> onSuccess(result) },
                onFailure = { throwable -> onFailure(paymentRequestAvroModel, throwable) }
            )
    }

    private fun onSuccess(result: SendResult<String, PaymentRequestAvroModel>) {
        val meta = result.recordMetadata
        logger.info("Send model key ={} to {}-{} at offset {} at {}", result.producerRecord.key(), meta.topic(), meta.partition(), meta.offset(), meta.timestamp())
    }

    private fun onFailure(model: PaymentRequestAvroModel, ex: Throwable) {
        val cause = ex.cause ?: ex
        logger.error("Failed to send model id={}: {}", model.id, cause.message, cause)
    }

}