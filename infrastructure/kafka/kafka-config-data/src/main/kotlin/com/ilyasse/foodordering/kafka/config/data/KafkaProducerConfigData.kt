package com.ilyasse.foodordering.kafka.config.data

import org.springframework.boot.context.properties.ConfigurationProperties

/**
 * Kafka producer settings, bound from the `kafka-producer-config.*` properties.
 * Bound through the constructor like [KafkaConfigData].
 */
@ConfigurationProperties(prefix = "kafka-producer-config")
data class KafkaProducerConfigData(
    val keySerializerClass: String,
    val valueSerializerClass: String,
    val compressionType: String,
    val acks: String,
    val batchSize: Int,
    val batchSizeBoostFactor: Int,
    val lingerMs: Int,
    val requestTimeoutMs: Int,
    val retryCount: Int,
)
