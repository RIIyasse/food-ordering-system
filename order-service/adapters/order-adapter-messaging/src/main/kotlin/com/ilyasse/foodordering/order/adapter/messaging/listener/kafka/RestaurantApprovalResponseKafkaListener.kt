package com.ilyasse.foodordering.order.adapter.messaging.listener.kafka

import com.ilyasse.foodordering.kafka.consumer.KafkaConsumer
import com.ilyasse.foodordering.kafka.order.avro.model.OrderApprovalStatus
import com.ilyasse.foodordering.kafka.order.avro.model.RestaurantApprovalResponseAvroModel
import com.ilyasse.foodordering.order.application.saga.restaurantapproval.HandleRestaurantApprovalResponseUseCase
import com.ilyasse.foodordering.order.adapter.messaging.mapper.toRestaurantApprovalResponse
import com.ilyasse.foodordering.order.domain.exception.OrderNotFoundException
import org.slf4j.LoggerFactory
import org.springframework.dao.DataAccessException
import org.springframework.kafka.annotation.KafkaListener
import org.springframework.kafka.support.KafkaHeaders
import org.springframework.messaging.handler.annotation.Header
import org.springframework.messaging.handler.annotation.Payload
import org.springframework.stereotype.Component

@Component
class RestaurantApprovalResponseKafkaListener(
    private val handleRestaurantApprovalResponseUseCase: HandleRestaurantApprovalResponseUseCase,
) : KafkaConsumer<RestaurantApprovalResponseAvroModel> {

    private val logger = LoggerFactory.getLogger(RestaurantApprovalResponseKafkaListener::class.java)

    @KafkaListener(
        id = "\${kafka-consumer-config.restaurant-approval-response-consumer-group-id}",
        topics = ["\${order-service.restaurant-approval-response-topic-name}"],
    )
    override fun receive(
        @Payload messages: List<RestaurantApprovalResponseAvroModel>,
        @Header(KafkaHeaders.RECEIVED_KEY) keys: List<String>,
        @Header(KafkaHeaders.RECEIVED_PARTITION) partitions: List<Int>,
        @Header(KafkaHeaders.OFFSET) offsets: List<Long>

    ) {
        logger.info("{} number of restaurant approval responses received with keys:{}, partitions:{} and offsets: {}", messages.size, keys.toString(), partitions.toString(), offsets.toString())

        messages.forEach { message ->
            try {
                handleRestaurantResponse(message)
            } catch (e: DataAccessException) {
                logger.logDuplicateOrRethrow(e, "RestaurantApprovalResponseKafkaListener", message.orderId)
            } catch (e: OrderNotFoundException) {
                logger.error("No order found for order id: {}", message.orderId, e)
            }
        }
    }

    private fun handleRestaurantResponse(message: RestaurantApprovalResponseAvroModel) {
        logger.info("Processing orderApprovalStaus: {} for order id: {}", message.orderApprovalStatus, message.orderId)

        val restaurantApprovalResponse = message.toRestaurantApprovalResponse()
        when (message.orderApprovalStatus) {
            OrderApprovalStatus.APPROVED -> handleRestaurantApprovalResponseUseCase.orderApproved(restaurantApprovalResponse)
            OrderApprovalStatus.REJECTED -> handleRestaurantApprovalResponseUseCase.orderRejected(restaurantApprovalResponse)
            null -> logger.error("Restaurant approval response without status for order id: {}", message.orderId)
        }
    }
}