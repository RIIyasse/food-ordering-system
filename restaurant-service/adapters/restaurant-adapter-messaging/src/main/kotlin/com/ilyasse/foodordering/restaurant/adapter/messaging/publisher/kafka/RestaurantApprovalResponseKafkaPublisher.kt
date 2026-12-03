package com.ilyasse.foodordering.restaurant.adapter.messaging.publisher.kafka

import com.ilyasse.foodordering.kafka.order.avro.model.RestaurantApprovalResponseAvroModel
import com.ilyasse.foodordering.kafka.producer.service.KafkaProducer
import com.ilyasse.foodordering.outbox.OutboxStatus
import com.ilyasse.foodordering.restaurant.adapter.messaging.config.RestaurantMessagingConfigData
import com.ilyasse.foodordering.restaurant.adapter.messaging.mapper.toAvro
import com.ilyasse.foodordering.restaurant.application.outbox.order.OrderOutboxMessage
import com.ilyasse.foodordering.restaurant.application.port.output.messaging.order.RestaurantApprovalResponsePublisher
import org.springframework.stereotype.Component
import java.util.concurrent.CompletableFuture

/** Sends the approval responses of the order outbox to the restaurant-approval-response topic. */
@Component
class RestaurantApprovalResponseKafkaPublisher(
    private val restaurantMessagingConfigData: RestaurantMessagingConfigData,
    private val kafkaProducer: KafkaProducer<String, RestaurantApprovalResponseAvroModel>,
) : RestaurantApprovalResponsePublisher {

    override fun publish(orderOutboxMessage: OrderOutboxMessage): CompletableFuture<OutboxStatus> =
        kafkaProducer.sendOutboxMessage(
            topicName = restaurantMessagingConfigData.restaurantApprovalResponseTopicName,
            sagaId = orderOutboxMessage.sagaId,
        ) {
            orderOutboxMessage.payload.toAvro(orderOutboxMessage.sagaId)
        }
}
