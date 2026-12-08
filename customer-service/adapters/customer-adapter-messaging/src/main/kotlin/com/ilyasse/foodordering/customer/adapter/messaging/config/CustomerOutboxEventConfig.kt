package com.ilyasse.foodordering.customer.adapter.messaging.config

import com.ilyasse.foodordering.kafka.order.avro.model.CustomerAvroModel
import com.ilyasse.foodordering.outbox.ConditionalOnOutboxCdc
import com.ilyasse.foodordering.outbox.OutboxEventSchema
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

/** The schemas of the events customer-service writes to `outbox_event`, registered at startup. */
@Configuration
@ConditionalOnOutboxCdc
class CustomerOutboxEventConfig {

    @Bean
    fun customerEventSchema(customerMessagingConfigData: CustomerMessagingConfigData): OutboxEventSchema =
        OutboxEventSchema(customerMessagingConfigData.customerTopicName, CustomerAvroModel.getClassSchema())
}
