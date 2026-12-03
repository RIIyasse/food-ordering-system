package com.ilyasse.foodordering.customer.adapter.messaging.publisher.kafka

import com.ilyasse.foodordering.customer.adapter.messaging.config.CustomerMessagingConfigData
import com.ilyasse.foodordering.customer.adapter.messaging.mapper.toAvro
import com.ilyasse.foodordering.customer.application.outbox.CustomerOutboxMessage
import com.ilyasse.foodordering.customer.application.port.output.messaging.CustomerEventPublisher
import com.ilyasse.foodordering.kafka.order.avro.model.CustomerAvroModel
import com.ilyasse.foodordering.kafka.producer.service.KafkaProducer
import com.ilyasse.foodordering.outbox.OutboxStatus
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component
import java.util.concurrent.CompletableFuture

/**
 * Sends the events of the customer outbox to the customer topic, keyed by the customer id: all the events of one
 * customer go to the same partition, so the consumers read them in the order they were sent.
 *
 * The future completes with COMPLETED once Kafka acknowledges the record, FAILED if it does not. If building or
 * sending the record throws, it completes with STARTED: the message stays STARTED and the relay sends it again on its
 * next run.
 */
@Component
class CustomerEventKafkaPublisher(
    private val customerMessagingConfigData: CustomerMessagingConfigData,
    private val kafkaProducer: KafkaProducer<String, CustomerAvroModel>,
) : CustomerEventPublisher {

    private val logger = LoggerFactory.getLogger(javaClass)

    override fun publish(customerOutboxMessage: CustomerOutboxMessage): CompletableFuture<OutboxStatus> {
        val topicName = customerMessagingConfigData.customerTopicName
        val payload = customerOutboxMessage.payload
        return try {
            kafkaProducer.send(topicName, payload.customerId.toString(), payload.toAvro()).handle { result, throwable ->
                if (throwable == null) {
                    val metadata = result.recordMetadata
                    logger.info("{} event of customer id: {} sent to topic: {} partition: {} offset: {}",
                        payload.eventType, payload.customerId, metadata.topic(), metadata.partition(), metadata.offset())
                    OutboxStatus.COMPLETED
                } else {
                    logger.error("Error while sending {} event of customer id: {} to topic: {}",
                        payload.eventType, payload.customerId, topicName, throwable)
                    OutboxStatus.FAILED
                }
            }
        } catch (e: Exception) {
            logger.error("Could not send the event of customer id: {} to topic: {}", payload.customerId, topicName, e)
            CompletableFuture.completedFuture(OutboxStatus.STARTED)
        }
    }
}
