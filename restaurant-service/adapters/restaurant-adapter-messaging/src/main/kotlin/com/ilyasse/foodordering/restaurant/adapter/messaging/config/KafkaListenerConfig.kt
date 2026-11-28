package com.ilyasse.foodordering.restaurant.adapter.messaging.config

import org.springframework.context.annotation.Configuration
import org.springframework.kafka.annotation.EnableKafka

/**
 * Turns on @KafkaListener processing. Spring Boot 4 only does it in its spring-boot-kafka auto-configuration
 * module, which this project does not use (kafka-consumer builds the listener container factory itself),
 * so without this the approval request listener would never start.
 */
@Configuration
@EnableKafka
class KafkaListenerConfig
