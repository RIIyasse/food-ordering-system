package com.ilyasse.foodordering.order.adapter.messaging.publisher.kafka

import com.ilyasse.foodordering.kafka.order.avro.model.RestaurantApprovalRequestAvroModel
import com.ilyasse.foodordering.kafka.producer.service.KafkaProducer
import com.ilyasse.foodordering.order.adapter.messaging.config.OrderMessagingConfigData
import com.ilyasse.foodordering.order.adapter.messaging.mapper.toAvro
import com.ilyasse.foodordering.order.application.outbox.OutboxPayloadSerializer
import com.ilyasse.foodordering.order.application.outbox.restaurantapproval.RestaurantApprovalOutboxMessage
import com.ilyasse.foodordering.order.application.outbox.restaurantapproval.RestaurantApprovalRequestPayload
import com.ilyasse.foodordering.order.application.port.output.messaging.restaurantapproval.RestaurantApprovalRequestPublisher
import com.ilyasse.foodordering.outbox.OutboxStatus
import org.springframework.stereotype.Component
import java.util.function.BiConsumer

/** Sends the requests of the restaurant approval outbox to the restaurant-approval-request topic. */
@Component
class RestaurantApprovalRequestKafkaPublisher(
    private val orderMessagingConfigData: OrderMessagingConfigData,
    private val kafkaProducer: KafkaProducer<String, RestaurantApprovalRequestAvroModel>,
    private val outboxPayloadSerializer: OutboxPayloadSerializer,
) : RestaurantApprovalRequestPublisher {

    override fun publish(
        restaurantApprovalOutboxMessage: RestaurantApprovalOutboxMessage,
        outboxCallback: BiConsumer<RestaurantApprovalOutboxMessage, OutboxStatus>,
    ) = kafkaProducer.sendOutboxMessage(
        topicName = orderMessagingConfigData.restaurantApprovalRequestTopicName,
        sagaId = restaurantApprovalOutboxMessage.sagaId,
        onResult = { status -> outboxCallback.accept(restaurantApprovalOutboxMessage, status) },
    ) {
        outboxPayloadSerializer
            .deserialize(restaurantApprovalOutboxMessage.payload, RestaurantApprovalRequestPayload::class.java)
            .toAvro(restaurantApprovalOutboxMessage.sagaId)
    }
}
