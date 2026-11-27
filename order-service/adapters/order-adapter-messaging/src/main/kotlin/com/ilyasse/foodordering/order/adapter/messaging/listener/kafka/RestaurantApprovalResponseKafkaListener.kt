package com.ilyasse.foodordering.order.adapter.messaging.listener.kafka

import com.ilyasse.foodordering.KafkaConsumer
import com.ilyasse.foodordering.kafka.order.avro.model.OrderApprovalStatus
import com.ilyasse.foodordering.kafka.order.avro.model.RestaurantApprovalResponseAvroModel
import com.ilyasse.foodordering.order.application.ports.input.message.listener.restaurant.RestaurantResponseMessageListener
import com.ilyasse.foodordering.order.adapter.messaging.mapper.OrderMessagingDataMapper
import org.slf4j.LoggerFactory
import org.springframework.kafka.annotation.KafkaListener
import org.springframework.kafka.support.KafkaHeaders
import org.springframework.messaging.handler.annotation.Header
import org.springframework.messaging.handler.annotation.Payload
import org.springframework.stereotype.Component

@Component
class RestaurantApprovalResponseKafkaListener(
    private val restaurantResponseMessageListener: RestaurantResponseMessageListener,
    private val orderMessagingDataMapper: OrderMessagingDataMapper
) : KafkaConsumer<RestaurantApprovalResponseAvroModel> {

    private val logger = LoggerFactory.getLogger(RestaurantApprovalResponseKafkaListener::class.java)

    @KafkaListener(
        id = "kafka-consumer-config.restaurant-approval-consumer-group-id",
        topics = ["order-service.restaurant-approval-response-topic-name"]
    )
    override fun receive(
        @Payload messages: List<RestaurantApprovalResponseAvroModel>,
        @Header(KafkaHeaders.RECEIVED_KEY) keys: List<String>,
        @Header(KafkaHeaders.RECEIVED_PARTITION) partitions: List<Int>,
        @Header(KafkaHeaders.OFFSET) offsets: List<Long>

    ) {
        logger.info(
            "{} number of payment responses received with keys:{}, partitions:{} and offsets: {}",
            messages.size,
            keys.toString(),
            partitions.toString(),
            offsets.toString()
        )

        messages.forEach { message ->
            if (OrderApprovalStatus.APPROVED == message.orderApprovalStatus) {
                logger.info("Restaurant approved for the order id : {}", message.orderId)
                restaurantResponseMessageListener.orderApproved(
                    orderMessagingDataMapper.restaurantResponseAvroModelToRestaurantResponse(
                        message
                    )
                )
                return
            }
            if (OrderApprovalStatus.REJECTED == message.orderApprovalStatus) {
                logger.info("Restaurant rejected for the order id : {}", message.orderId)
                restaurantResponseMessageListener.orderRejected(
                    orderMessagingDataMapper.restaurantResponseAvroModelToRestaurantResponse(
                        message
                    )
                )

            }
        }
    }
}