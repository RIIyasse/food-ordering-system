package com.ilyasse.foodordering.order.adapter.messaging.config

import org.springframework.boot.context.properties.ConfigurationProperties

/**
 * Kafka topics of the order service, bound from the `order-service.*` properties.
 * Only this adapter knows the topics: the application layer just calls its output ports.
 *
 * Immutable: Spring Boot binds the properties through the constructor, and a missing property fails at startup.
 * Not a @Configuration/@Component (Spring would then try to inject the constructor's Strings as beans):
 * register it with `@ConfigurationPropertiesScan("com.ilyasse.foodordering")` in the service's bootstrap module.
 */
@ConfigurationProperties(prefix = "order-service")
data class OrderMessagingConfigData(
    val paymentRequestTopicName: String,
    val paymentResponseTopicName: String,
    val restaurantApprovalRequestTopicName: String,
    val restaurantApprovalResponseTopicName: String,
    val customerTopicName: String,
)
