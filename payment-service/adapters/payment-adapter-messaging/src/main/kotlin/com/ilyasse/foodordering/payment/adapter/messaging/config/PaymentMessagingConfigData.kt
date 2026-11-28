package com.ilyasse.foodordering.payment.adapter.messaging.config

import org.springframework.boot.context.properties.ConfigurationProperties

/**
 * Kafka topics of the payment service, bound from the `payment-service.*` properties.
 * Only this adapter knows the topics: the application layer just calls its output ports.
 *
 * Immutable: Spring Boot binds the properties through the constructor, and a missing property fails at startup.
 * Not a @Configuration/@Component (Spring would then try to inject the constructor's Strings as beans):
 * register it with `@ConfigurationPropertiesScan("com.ilyasse.foodordering")` in the service's bootstrap module.
 */
@ConfigurationProperties(prefix = "payment-service")
data class PaymentMessagingConfigData(
    val paymentRequestTopicName: String,
    val paymentResponseTopicName: String,
)
