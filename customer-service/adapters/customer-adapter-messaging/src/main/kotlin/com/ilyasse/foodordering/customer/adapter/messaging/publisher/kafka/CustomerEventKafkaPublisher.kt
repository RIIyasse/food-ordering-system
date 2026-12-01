package com.ilyasse.foodordering.customer.adapter.messaging.publisher.kafka

import com.ilyasse.foodordering.customer.adapter.messaging.config.CustomerMessagingConfigData
import com.ilyasse.foodordering.customer.adapter.messaging.mapper.toAvro
import com.ilyasse.foodordering.customer.application.outbox.CustomerOutboxMessage
import com.ilyasse.foodordering.customer.application.port.output.messaging.CustomerEventPublisher
import com.ilyasse.foodordering.kafka.order.avro.model.CustomerAvroModel
import com.ilyasse.foodordering.kafka.producer.service.KafkaProducer
import com.ilyasse.foodordering.kafka.producer.whenComplete
import com.ilyasse.foodordering.outbox.OutboxStatus
import org.slf4j.LoggerFactory
import org.springframework.kafka.support.SendResult
import org.springframework.stereotype.Component

/**
 * Sends the events of the customer outbox to the customer topic, keyed by the customer id: all the events of one
 * customer go to the same partition, so the consumers read them in the order they happened.
 *
 * [outboxCallback] gets COMPLETED once Kafka acknowledges the record, FAILED if it does not. If building or sending
 * the record throws, it is not called: the message stays STARTED and the relay sends it again on its next run.
 */
@Component
class CustomerEventKafkaPublisher(
    private val customerMessagingConfigData: CustomerMessagingConfigData,
    private val kafkaProducer: KafkaProducer<String, CustomerAvroModel>,
) : CustomerEventPublisher {

    private val logger = LoggerFactory.getLogger(javaClass)

    override fun publish(
        customerOutboxMessage: CustomerOutboxMessage,
        outboxCallback: (CustomerOutboxMessage, OutboxStatus) -> Unit,
    ) {
        val topicName = customerMessagingConfigData.customerTopicName
        val customerId = customerOutboxMessage.payload.customerId
        try {
            val record = customerOutboxMessage.payload.toAvro()
            kafkaProducer.send(topicName, customerId.toString(), record).whenComplete(
                onSuccess = { result -> onSendSuccess(result, customerOutboxMessage, outboxCallback) },
                onFailure = { throwable -> onSendFailure(throwable, topicName, customerOutboxMessage, outboxCallback) },
            )
        } catch (e: Exception) {
            logger.error("Could not send the event of customer id: {} to topic: {}", customerId, topicName, e)
        }
    }

    /** Kafka acknowledged the record: the outbox message is COMPLETED. */
    private fun onSendSuccess(
        result: SendResult<String, CustomerAvroModel>,
        customerOutboxMessage: CustomerOutboxMessage,
        outboxCallback: (CustomerOutboxMessage, OutboxStatus) -> Unit,
    ) {
        val metadata = result.recordMetadata
        logger.info("{} event of customer id: {} sent to topic: {} partition: {} offset: {}",
            customerOutboxMessage.payload.eventType, customerOutboxMessage.payload.customerId,
            metadata.topic(), metadata.partition(), metadata.offset())
        outboxCallback(customerOutboxMessage, OutboxStatus.COMPLETED)
    }

    /** Kafka did not acknowledge the record: the outbox message is FAILED. */
    private fun onSendFailure(
        throwable: Throwable,
        topicName: String,
        customerOutboxMessage: CustomerOutboxMessage,
        outboxCallback: (CustomerOutboxMessage, OutboxStatus) -> Unit,
    ) {
        logger.error("Error while sending {} event of customer id: {} to topic: {}",
            customerOutboxMessage.payload.eventType, customerOutboxMessage.payload.customerId, topicName, throwable)
        outboxCallback(customerOutboxMessage, OutboxStatus.FAILED)
    }
}
