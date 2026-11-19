package com.ilyasse.foodordering.kafka.consumer.config

import com.ilyasse.foodordering.kafka.config.data.KafkaConfigData
import com.ilyasse.foodordering.kafka.config.data.KafkaConsumerConfigData
import org.apache.avro.specific.SpecificRecordBase
import org.apache.kafka.clients.consumer.ConsumerConfig
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.kafka.config.ConcurrentKafkaListenerContainerFactory
import org.springframework.kafka.config.KafkaListenerContainerFactory
import org.springframework.kafka.core.ConsumerFactory
import org.springframework.kafka.core.DefaultKafkaConsumerFactory
import org.springframework.kafka.listener.ConcurrentMessageListenerContainer
import java.io.Serializable

@Configuration
@EnableConfigurationProperties(KafkaConfigData::class, KafkaConsumerConfigData::class)
class KafkaConsumerConfig<K : Serializable, V : SpecificRecordBase>(
    private val kafkaConfigData: KafkaConfigData,
    private val kafkaConsumerConfigData: KafkaConsumerConfigData,
) {

    @Bean
    fun consumerConfigs(): Map<String, Any> = mapOf(
        ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG to kafkaConfigData.bootstrapServers,
        ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG to kafkaConsumerConfigData.keyDeserializer,
        ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG to kafkaConsumerConfigData.valueDeserializer,
        ConsumerConfig.AUTO_OFFSET_RESET_CONFIG to kafkaConsumerConfigData.autoOffsetReset,
        kafkaConfigData.schemaRegistryUrlKey to kafkaConfigData.schemaRegistryUrl,
        kafkaConsumerConfigData.specificAvroReaderKey to kafkaConsumerConfigData.specificAvroReader,
        ConsumerConfig.SESSION_TIMEOUT_MS_CONFIG to kafkaConsumerConfigData.sessionTimeoutMs,
        ConsumerConfig.HEARTBEAT_INTERVAL_MS_CONFIG to kafkaConsumerConfigData.heartbeatIntervalMs,
        ConsumerConfig.MAX_POLL_INTERVAL_MS_CONFIG to kafkaConsumerConfigData.maxPollIntervalMs,
        ConsumerConfig.MAX_PARTITION_FETCH_BYTES_CONFIG to
            kafkaConsumerConfigData.maxPartitionFetchBytesDefault *
            kafkaConsumerConfigData.maxPartitionFetchBytesBoostFactor,
        ConsumerConfig.MAX_POLL_RECORDS_CONFIG to kafkaConsumerConfigData.maxPollRecords,
    )

    @Bean
    fun consumerFactory(): ConsumerFactory<K, V> = DefaultKafkaConsumerFactory(consumerConfigs())

    @Bean
    fun kafkaListenerContainerFactory(): KafkaListenerContainerFactory<ConcurrentMessageListenerContainer<K, V>> =
        ConcurrentKafkaListenerContainerFactory<K, V>().apply {
            setConsumerFactory(consumerFactory())
            setBatchListener(kafkaConsumerConfigData.batchListener)
            setConcurrency(kafkaConsumerConfigData.concurrencyLevel)
            setAutoStartup(kafkaConsumerConfigData.autoStartup)
            containerProperties.pollTimeout = kafkaConsumerConfigData.pollTimeoutMs
        }
}
