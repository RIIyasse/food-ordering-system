package com.ilyasse.foodordering.order.adapter.messaging.listener.kafka

import com.ilyasse.foodordering.kafka.consumer.KafkaConsumer
import com.ilyasse.foodordering.kafka.order.avro.model.CustomerAvroModel
import com.ilyasse.foodordering.kafka.order.avro.model.CustomerEventType
import com.ilyasse.foodordering.order.adapter.messaging.mapper.toCustomerSnapshot
import com.ilyasse.foodordering.order.application.usecase.synccustomer.HandleCustomerEventUseCase
import org.slf4j.LoggerFactory
import org.springframework.kafka.annotation.KafkaListener
import org.springframework.kafka.support.KafkaHeaders
import org.springframework.messaging.handler.annotation.Header
import org.springframework.messaging.handler.annotation.Payload
import org.springframework.stereotype.Component

/**
 * Keeps order-service's copy of the customers up to date from the customer topic. The events of one customer share a
 * key (its id), but a retried or concurrently sent event can still come late: the use case keeps a copy only if the
 * event's version is newer, so an event delivered twice or late changes nothing.
 * A failure is not caught here: the Kafka error handler retries the message.
 */
@Component
class CustomerKafkaListener(
    private val handleCustomerEventUseCase: HandleCustomerEventUseCase,
) : KafkaConsumer<CustomerAvroModel> {

    private val logger = LoggerFactory.getLogger(CustomerKafkaListener::class.java)

    @KafkaListener(
        id = "\${kafka-consumer-config.customer-consumer-group-id}",
        topics = ["\${order-service.customer-topic-name}"],
    )
    override fun receive(
        @Payload messages: List<CustomerAvroModel>,
        @Header(KafkaHeaders.RECEIVED_KEY) keys: List<String>,
        @Header(KafkaHeaders.RECEIVED_PARTITION) partitions: List<Int>,
        @Header(KafkaHeaders.OFFSET) offsets: List<Long>,
    ) {
        logger.info(
            "{} number of customer events received with keys:{}, partitions:{} and offsets: {}",
            messages.size, keys, partitions, offsets,
        )

        messages.forEach { message ->
            logger.info("Processing {} event for customer id: {}", message.customerEventType, message.id)
            when (message.customerEventType) {
                CustomerEventType.CREATED, CustomerEventType.UPDATED ->
                    handleCustomerEventUseCase.customerSaved(message.toCustomerSnapshot())
                CustomerEventType.DELETED -> handleCustomerEventUseCase.customerDeleted(message.toCustomerSnapshot())
                null -> logger.error("Customer event without type for customer id: {}", message.id)
            }
        }
    }
}
