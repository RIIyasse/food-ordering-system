package com.ilyasse.foodordering.order.adapter.messaging.config

import com.ilyasse.foodordering.kafka.order.avro.model.PaymentRequestAvroModel
import com.ilyasse.foodordering.kafka.order.avro.model.RestaurantApprovalRequestAvroModel
import com.ilyasse.foodordering.outbox.OutboxEventSchema
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

/** The schemas of the events order-service writes to `outbox_event`, registered at startup. */
@Configuration
class OrderOutboxEventConfig {

    @Bean
    fun paymentRequestSchema(orderMessagingConfigData: OrderMessagingConfigData): OutboxEventSchema =
        OutboxEventSchema(orderMessagingConfigData.paymentRequestTopicName, PaymentRequestAvroModel.getClassSchema())

    @Bean
    fun restaurantApprovalRequestSchema(orderMessagingConfigData: OrderMessagingConfigData): OutboxEventSchema =
        OutboxEventSchema(
            orderMessagingConfigData.restaurantApprovalRequestTopicName,
            RestaurantApprovalRequestAvroModel.getClassSchema(),
        )
}
