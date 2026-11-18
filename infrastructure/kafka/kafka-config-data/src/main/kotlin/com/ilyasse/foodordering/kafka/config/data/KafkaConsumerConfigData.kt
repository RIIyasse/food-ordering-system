package com.ilyasse.foodordering.kafka.config.data

import org.springframework.boot.context.properties.ConfigurationProperties

/**
 * Kafka consumer settings, bound from the `kafka-consumer-config.*` properties.
 * Bound through the constructor like [KafkaConfigData].
 */
@ConfigurationProperties(prefix = "kafka-consumer-config")
data class KafkaConsumerConfigData(
    val keyDeserializer: String,
    val valueDeserializer: String,
    val autoOffsetReset: String,
    val specificAvroReaderKey: String,
    val specificAvroReader: String,
    val batchListener: Boolean,
    val autoStartup: Boolean,
    val concurrencyLevel: Int,
    val sessionTimeoutMs: Int,
    val heartbeatIntervalMs: Int,
    val maxPollIntervalMs: Int,
    val pollTimeoutMs: Long,
    val maxPollRecords: Int,
    val maxPartitionFetchBytesDefault: Int,
    val maxPartitionFetchBytesBoostFactor: Int,
)
