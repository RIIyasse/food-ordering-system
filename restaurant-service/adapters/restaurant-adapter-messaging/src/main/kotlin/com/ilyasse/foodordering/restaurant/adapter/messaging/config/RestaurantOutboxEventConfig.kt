package com.ilyasse.foodordering.restaurant.adapter.messaging.config

import com.ilyasse.foodordering.kafka.order.avro.model.RestaurantApprovalResponseAvroModel
import com.ilyasse.foodordering.outbox.ConditionalOnOutboxCdc
import com.ilyasse.foodordering.outbox.OutboxEventSchema
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

/** The schemas of the events restaurant-service writes to `outbox_event`, registered at startup. */
@Configuration
@ConditionalOnOutboxCdc
class RestaurantOutboxEventConfig {

    @Bean
    fun restaurantApprovalResponseSchema(restaurantMessagingConfigData: RestaurantMessagingConfigData): OutboxEventSchema =
        OutboxEventSchema(
            restaurantMessagingConfigData.restaurantApprovalResponseTopicName,
            RestaurantApprovalResponseAvroModel.getClassSchema(),
        )
}
