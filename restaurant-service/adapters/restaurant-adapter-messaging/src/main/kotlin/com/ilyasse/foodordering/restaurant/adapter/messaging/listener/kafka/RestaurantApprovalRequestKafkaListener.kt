package com.ilyasse.foodordering.restaurant.adapter.messaging.listener.kafka

import com.ilyasse.foodordering.kafka.consumer.KafkaConsumer
import com.ilyasse.foodordering.kafka.order.avro.model.RestaurantApprovalRequestAvroModel
import com.ilyasse.foodordering.restaurant.adapter.messaging.mapper.RestaurantMessagingDataMapper
import com.ilyasse.foodordering.restaurant.application.exception.RestaurantApplicationServiceException
import com.ilyasse.foodordering.restaurant.application.messaging.restaurantapproval.RestaurantApprovalRequestMessageListener
import com.ilyasse.foodordering.restaurant.domain.exception.RestaurantNotFoundException
import org.slf4j.LoggerFactory
import org.springframework.dao.DataAccessException
import org.springframework.kafka.annotation.KafkaListener
import org.springframework.kafka.support.KafkaHeaders
import org.springframework.messaging.handler.annotation.Header
import org.springframework.messaging.handler.annotation.Payload
import org.springframework.stereotype.Component
import java.sql.SQLException

@Component
class RestaurantApprovalRequestKafkaListener(
    private val restaurantApprovalRequestMessageListener: RestaurantApprovalRequestMessageListener,
    private val restaurantMessagingDataMapper: RestaurantMessagingDataMapper,
) : KafkaConsumer<RestaurantApprovalRequestAvroModel> {

    private val logger = LoggerFactory.getLogger(RestaurantApprovalRequestKafkaListener::class.java)

    @KafkaListener(
        id = "\${kafka-consumer-config.restaurant-approval-consumer-group-id}",
        topics = ["\${restaurant-service.restaurant-approval-request-topic-name}"],
    )
    override fun receive(
        @Payload messages: List<RestaurantApprovalRequestAvroModel>,
        @Header(KafkaHeaders.RECEIVED_KEY) keys: List<String>,
        @Header(KafkaHeaders.RECEIVED_PARTITION) partitions: List<Int>,
        @Header(KafkaHeaders.OFFSET) offsets: List<Long>,
    ) {
        logger.info(
            "{} number of orders approval requests received with keys {}, partitions {} and offsets {}, sending for restaurant approval",
            messages.size, keys, partitions, offsets,
        )

        messages.forEach { message ->
            try {
                logger.info("Processing order approval for order id: {}", message.orderId)
                restaurantApprovalRequestMessageListener.approveOrder(
                    restaurantMessagingDataMapper.restaurantApprovalRequestAvroModelToRestaurantApproval(message),
                )
            } catch (e: DataAccessException) {
                val sqlState = (e.rootCause as? SQLException)?.sqlState
                // Another copy of the same request saved its outbox message first: this one is a duplicate.
                if (sqlState == UNIQUE_VIOLATION_SQL_STATE) {
                    logger.error(
                        "Caught unique constraint exception with sql state: {} in RestaurantApprovalRequestKafkaListener for order id: {}",
                        sqlState, message.orderId,
                    )
                } else {
                    throw RestaurantApplicationServiceException(
                        "Throwing DataAccessException in RestaurantApprovalRequestKafkaListener: ${e.message}", e,
                    )
                }
            } catch (e: RestaurantNotFoundException) {
                // Nothing to approve: the restaurant does not exist or sells none of the ordered products.
                logger.error("No restaurant found for restaurant id: {}, and order id: {}", message.restaurantId, message.orderId)
            }
        }
    }

    private companion object {
        /** SQLSTATE of a unique constraint violation (PostgreSQL's PSQLState.UNIQUE_VIOLATION). */
        const val UNIQUE_VIOLATION_SQL_STATE = "23505"
    }
}
