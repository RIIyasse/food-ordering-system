package com.ilyasse.foodordering.payment.adapter.messaging.config

import com.ilyasse.foodordering.kafka.order.avro.model.PaymentResponseAvroModel
import com.ilyasse.foodordering.outbox.ConditionalOnOutboxCdc
import com.ilyasse.foodordering.outbox.OutboxEventSchema
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

/** The schemas of the events payment-service writes to `outbox_event`, registered at startup. */
@Configuration
@ConditionalOnOutboxCdc
class PaymentOutboxEventConfig {

    @Bean
    fun paymentResponseSchema(paymentMessagingConfigData: PaymentMessagingConfigData): OutboxEventSchema =
        OutboxEventSchema(paymentMessagingConfigData.paymentResponseTopicName, PaymentResponseAvroModel.getClassSchema())
}
