package com.ilyasse.foodordering.kafka.config.data

import org.springframework.boot.context.properties.ConfigurationProperties

/**
 * Kafka cluster and Schema Registry settings, bound from the `kafka-config.*` properties.
 *
// * Immutable: Spring Boot binds the properties through the constructor, and a missing property fails at startup.
 * Register it in the service's container with `@ConfigurationPropertiesScan("com.ilyasse.foodordering")`
 * (or `@EnableConfigurationProperties(KafkaConfigData::class)`).
 */
@ConfigurationProperties(prefix = "kafka-config")
data class KafkaConfigData(
    val bootstrapServers: String,
    val schemaRegistryUrlKey: String,
    val schemaRegistryUrl: String,
    val numOfPartitions: Int,
    val replicationFactor: Short,
)
