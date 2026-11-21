package com.ilyasse.foodordering.order.application.service.config

import org.springframework.boot.context.properties.ConfigurationProperties

/**
 * Order service settings, bound from the `order-service.*` properties.
 *
 * Immutable: Spring Boot binds the properties through the constructor, and a missing property fails at startup.
 * Not a @Configuration/@Component (Spring would then try to inject the constructor's Strings as beans):
 * register it with `@ConfigurationPropertiesScan("com.ilyasse.foodordering")` in the service's container.
 */
@ConfigurationProperties(prefix = "order-service")
data class OrderServiceConfigData(
    val paymentRequestTopicName: String,
    val paymentResponseTopicName: String,
    val restaurantApprovalRequestTopicName: String,
    val restaurantApprovalResponseTopicName: String,
)
