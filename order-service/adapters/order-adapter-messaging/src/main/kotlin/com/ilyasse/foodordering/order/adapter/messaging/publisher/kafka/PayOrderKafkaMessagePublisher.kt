package com.ilyasse.foodordering.order.adapter.messaging.publisher.kafka

import com.ilyasse.foodordering.kafka.order.avro.model.RestaurantApprovalRequestAvroModel
import com.ilyasse.foodordering.kafka.producer.service.KafkaProducer
import com.ilyasse.foodordering.order.adapter.messaging.config.OrderMessagingConfigData
import com.ilyasse.foodordering.order.application.port.output.messaging.OrderPaidRestaurantRequestMessagePublisher
import com.ilyasse.foodordering.order.domain.event.OrderPaidEvent
import com.ilyasse.foodordering.order.adapter.messaging.mapper.OrderMessagingDataMapper
import com.ilyasse.foodordering.order.adapter.messaging.whenComplete
import org.slf4j.LoggerFactory
import org.springframework.kafka.support.SendResult
import org.springframework.stereotype.Component

@Component
class PayOrderKafkaMessagePublisher(
    private val orderMessagingDataMapper: OrderMessagingDataMapper,
    private val orderMessagingConfigData: OrderMessagingConfigData,
    private val kafkaProducer: KafkaProducer<String, RestaurantApprovalRequestAvroModel>

) : OrderPaidRestaurantRequestMessagePublisher {

    private val logger = LoggerFactory.getLogger(OrderPaidRestaurantRequestMessagePublisher::class.java)

    override fun publish(event: com.ilyasse.foodordering.order.domain.event.OrderPaidEvent) {
        val orderId = event.order.id.value.toString()
        logger.info("Received orderPaidEvent for id=${orderId}")

        val restaurantApprovalRequestAvroModel = orderMessagingDataMapper.orderPaidEventToRestaurantApprovalRequestAvroModel(event)

        kafkaProducer.send(orderMessagingConfigData.restaurantApprovalRequestTopicName, orderId, restaurantApprovalRequestAvroModel)
            .whenComplete(
                onSuccess = { result -> onSuccess(result) },
                onFailure = { throwable -> onFailure(restaurantApprovalRequestAvroModel, throwable) }
            )

        logger.info("${restaurantApprovalRequestAvroModel.javaClass.name} published successfully for order id=${orderId}")
    }

    private fun onSuccess(result: SendResult<String, RestaurantApprovalRequestAvroModel>) {
        val meta = result.recordMetadata
        logger.info(
            "Send model key ={} to {}-{} at offset {} at {}",
            result.producerRecord.key(),
            meta.topic(),
            meta.partition(),
            meta.offset(),
            meta.timestamp()
        )
    }

    private fun onFailure(model: RestaurantApprovalRequestAvroModel, ex: Throwable) {
        val cause = ex.cause ?: ex
        logger.error("Failed to send eventName={} with id={}: {}", model.javaClass.name, model.id, cause.message, cause)
    }

}