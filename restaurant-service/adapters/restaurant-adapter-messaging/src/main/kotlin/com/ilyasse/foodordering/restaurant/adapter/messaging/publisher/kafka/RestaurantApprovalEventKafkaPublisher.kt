package com.ilyasse.foodordering.restaurant.adapter.messaging.publisher.kafka

import com.ilyasse.foodordering.kafka.order.avro.model.RestaurantApprovalResponseAvroModel
import com.ilyasse.foodordering.kafka.producer.service.KafkaProducer
import com.ilyasse.foodordering.kafka.producer.whenComplete
import com.ilyasse.foodordering.outbox.OutboxStatus
import com.ilyasse.foodordering.restaurant.adapter.messaging.config.RestaurantMessagingConfigData
import com.ilyasse.foodordering.restaurant.adapter.messaging.mapper.RestaurantMessagingDataMapper
import com.ilyasse.foodordering.restaurant.application.outbox.model.OrderOutboxMessage
import com.ilyasse.foodordering.restaurant.application.port.output.messaging.RestaurantApprovalResponseMessagePublisher
import org.slf4j.LoggerFactory
import org.springframework.kafka.support.SendResult
import org.springframework.stereotype.Component

@Component
class RestaurantApprovalEventKafkaPublisher(
    private val restaurantMessagingDataMapper: RestaurantMessagingDataMapper,
    private val restaurantMessagingConfigData: RestaurantMessagingConfigData,
    private val kafkaProducer: KafkaProducer<String, RestaurantApprovalResponseAvroModel>,
) : RestaurantApprovalResponseMessagePublisher {

    private val logger = LoggerFactory.getLogger(RestaurantApprovalEventKafkaPublisher::class.java)

    override fun publish(
        orderOutboxMessage: OrderOutboxMessage,
        outboxCallback: (OrderOutboxMessage, OutboxStatus) -> Unit,
    ) {
        val orderEventPayload = orderOutboxMessage.payload
        val sagaId = orderOutboxMessage.sagaId.toString()
        val topicName = restaurantMessagingConfigData.restaurantApprovalResponseTopicName
        logger.info("Received OrderOutboxMessage for order id: {} and saga id: {}", orderEventPayload.orderId, sagaId)

        try {
            val restaurantApprovalResponseAvroModel = restaurantMessagingDataMapper
                .orderEventPayloadToRestaurantApprovalResponseAvroModel(orderOutboxMessage.sagaId, orderEventPayload)

            kafkaProducer.send(topicName, sagaId, restaurantApprovalResponseAvroModel)
                .whenComplete(
                    onSuccess = { result ->
                        logSuccess(result, orderEventPayload.orderId.toString())
                        outboxCallback(orderOutboxMessage, OutboxStatus.COMPLETED)
                    },
                    onFailure = { throwable ->
                        logger.error(
                            "Error while sending RestaurantApprovalResponseAvroModel with message: {} and outbox type: {} to topic {}",
                            restaurantApprovalResponseAvroModel, orderOutboxMessage.javaClass.name, topicName, throwable,
                        )
                        outboxCallback(orderOutboxMessage, OutboxStatus.FAILED)
                    },
                )
            logger.info(
                "RestaurantApprovalResponseAvroModel sent to kafka for order id: {} and saga id: {}",
                restaurantApprovalResponseAvroModel.orderId, sagaId,
            )
        } catch (e: Exception) {
            // The message stays STARTED in the outbox: the scheduler sends it again on its next run.
            logger.error(
                "Error while sending RestaurantApprovalResponseAvroModel message to kafka with order id: {} and saga id: {}, error: {}",
                orderEventPayload.orderId, sagaId, e.message,
            )
        }
    }

    private fun logSuccess(result: SendResult<String, RestaurantApprovalResponseAvroModel>, orderId: String) {
        val metadata = result.recordMetadata
        logger.info(
            "Received successful response from Kafka for order id: {} Topic: {} Partition: {} Offset: {} Timestamp: {}",
            orderId, metadata.topic(), metadata.partition(), metadata.offset(), metadata.timestamp(),
        )
    }
}
