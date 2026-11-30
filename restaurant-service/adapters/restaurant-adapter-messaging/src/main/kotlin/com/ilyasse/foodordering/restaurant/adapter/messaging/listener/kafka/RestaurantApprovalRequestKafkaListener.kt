package com.ilyasse.foodordering.restaurant.adapter.messaging.listener.kafka

import com.ilyasse.foodordering.kafka.consumer.KafkaConsumer
import com.ilyasse.foodordering.kafka.order.avro.model.RestaurantApprovalRequestAvroModel
import com.ilyasse.foodordering.restaurant.adapter.messaging.mapper.toRestaurantApprovalRequest
import com.ilyasse.foodordering.restaurant.application.usecase.restaurantapproval.HandleRestaurantApprovalRequestUseCase
import com.ilyasse.foodordering.restaurant.domain.exception.RestaurantNotFoundException
import org.slf4j.LoggerFactory
import org.springframework.dao.DataAccessException
import org.springframework.kafka.annotation.KafkaListener
import org.springframework.kafka.support.KafkaHeaders
import org.springframework.messaging.handler.annotation.Header
import org.springframework.messaging.handler.annotation.Payload
import org.springframework.stereotype.Component

@Component
class RestaurantApprovalRequestKafkaListener(
    private val handleRestaurantApprovalRequestUseCase: HandleRestaurantApprovalRequestUseCase,
) : KafkaConsumer<RestaurantApprovalRequestAvroModel> {

    private val logger = LoggerFactory.getLogger(RestaurantApprovalRequestKafkaListener::class.java)

    @KafkaListener(
        id = "\${kafka-consumer-config.restaurant-approval-request-consumer-group-id}",
        topics = ["\${restaurant-service.restaurant-approval-request-topic-name}"],
    )
    override fun receive(
        @Payload messages: List<RestaurantApprovalRequestAvroModel>,
        @Header(KafkaHeaders.RECEIVED_KEY) keys: List<String>,
        @Header(KafkaHeaders.RECEIVED_PARTITION) partitions: List<Int>,
        @Header(KafkaHeaders.OFFSET) offsets: List<Long>,
    ) {
        logger.info(
            "{} number of approval requests received with keys:{}, partitions:{} and offsets: {}",
            messages.size, keys, partitions, offsets,
        )

        messages.forEach { message ->
            try {
                logger.info("Processing approval request for order id: {}", message.orderId)
                handleRestaurantApprovalRequestUseCase.approveOrder(message.toRestaurantApprovalRequest())
            } catch (e: DataAccessException) {
                logger.logDuplicateOrRethrow(e, "RestaurantApprovalRequestKafkaListener", message.orderId)
            } catch (e: RestaurantNotFoundException) {
                // Nothing to approve: the restaurant does not exist or sells none of the ordered products.
                logger.error("No restaurant found for restaurant id: {} and order id: {}", message.restaurantId, message.orderId, e)
            }
        }
    }
}
