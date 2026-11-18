package com.ilyasse.foodordering.kafka.config.data

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.springframework.boot.context.properties.ConfigurationPropertiesBindException
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.boot.test.context.runner.ApplicationContextRunner

class KafkaConfigDataBindingTest {

    @EnableConfigurationProperties(KafkaConfigData::class, KafkaConsumerConfigData::class, KafkaProducerConfigData::class)
    class Config

    private val contextRunner = ApplicationContextRunner()
        .withUserConfiguration(Config::class.java)
        .withPropertyValues(*KAFKA_CONFIG, *KAFKA_CONSUMER_CONFIG, *KAFKA_PRODUCER_CONFIG)

    @Test
    fun `binds the kafka-config properties`() {
        contextRunner.run { context ->
            assertThat(context.getBean(KafkaConfigData::class.java)).isEqualTo(
                KafkaConfigData(
                    bootstrapServers = "localhost:19092, localhost:29092, localhost:39092",
                    schemaRegistryUrlKey = "schema.registry.url",
                    schemaRegistryUrl = "http://localhost:8081",
                    numOfPartitions = 3,
                    replicationFactor = 3,
                )
            )
        }
    }

    @Test
    fun `binds the kafka-consumer-config properties`() {
        contextRunner.run { context ->
            assertThat(context.getBean(KafkaConsumerConfigData::class.java)).isEqualTo(
                KafkaConsumerConfigData(
                    keyDeserializer = "org.apache.kafka.common.serialization.StringDeserializer",
                    valueDeserializer = "io.confluent.kafka.serializers.KafkaAvroDeserializer",
                    autoOffsetReset = "earliest",
                    specificAvroReaderKey = "specific.avro.reader",
                    specificAvroReader = "true",
                    batchListener = true,
                    autoStartup = true,
                    concurrencyLevel = 3,
                    sessionTimeoutMs = 10000,
                    heartbeatIntervalMs = 3000,
                    maxPollIntervalMs = 300000,
                    pollTimeoutMs = 150L,
                    maxPollRecords = 500,
                    maxPartitionFetchBytesDefault = 1048576,
                    maxPartitionFetchBytesBoostFactor = 1,
                )
            )
        }
    }

    @Test
    fun `binds the kafka-producer-config properties`() {
        contextRunner.run { context ->
            assertThat(context.getBean(KafkaProducerConfigData::class.java)).isEqualTo(
                KafkaProducerConfigData(
                    keySerializerClass = "org.apache.kafka.common.serialization.StringSerializer",
                    valueSerializerClass = "io.confluent.kafka.serializers.KafkaAvroSerializer",
                    compressionType = "snappy",
                    acks = "all",
                    batchSize = 16384,
                    batchSizeBoostFactor = 100,
                    lingerMs = 5,
                    requestTimeoutMs = 60000,
                    retryCount = 5,
                )
            )
        }
    }

    @Test
    fun `fails at startup when a property is missing`() {
        ApplicationContextRunner()
            .withUserConfiguration(Config::class.java)
            .withPropertyValues(*KAFKA_CONFIG.filterNot { it.startsWith("kafka-config.bootstrap-servers") }.toTypedArray())
            .withPropertyValues(*KAFKA_CONSUMER_CONFIG, *KAFKA_PRODUCER_CONFIG)
            .run { context ->
                assertThat(context).hasFailed()
                assertThat(context.startupFailure).isInstanceOf(ConfigurationPropertiesBindException::class.java)
            }
    }

    private companion object {
        // Same keys as the services' application.yml (kebab-case, as in the course).
        val KAFKA_CONFIG = arrayOf(
            "kafka-config.bootstrap-servers=localhost:19092, localhost:29092, localhost:39092",
            "kafka-config.schema-registry-url-key=schema.registry.url",
            "kafka-config.schema-registry-url=http://localhost:8081",
            "kafka-config.num-of-partitions=3",
            "kafka-config.replication-factor=3",
        )

        val KAFKA_CONSUMER_CONFIG = arrayOf(
            "kafka-consumer-config.key-deserializer=org.apache.kafka.common.serialization.StringDeserializer",
            "kafka-consumer-config.value-deserializer=io.confluent.kafka.serializers.KafkaAvroDeserializer",
            "kafka-consumer-config.auto-offset-reset=earliest",
            "kafka-consumer-config.specific-avro-reader-key=specific.avro.reader",
            "kafka-consumer-config.specific-avro-reader=true",
            "kafka-consumer-config.batch-listener=true",
            "kafka-consumer-config.auto-startup=true",
            "kafka-consumer-config.concurrency-level=3",
            "kafka-consumer-config.session-timeout-ms=10000",
            "kafka-consumer-config.heartbeat-interval-ms=3000",
            "kafka-consumer-config.max-poll-interval-ms=300000",
            "kafka-consumer-config.poll-timeout-ms=150",
            "kafka-consumer-config.max-poll-records=500",
            "kafka-consumer-config.max-partition-fetch-bytes-default=1048576",
            "kafka-consumer-config.max-partition-fetch-bytes-boost-factor=1",
        )

        val KAFKA_PRODUCER_CONFIG = arrayOf(
            "kafka-producer-config.key-serializer-class=org.apache.kafka.common.serialization.StringSerializer",
            "kafka-producer-config.value-serializer-class=io.confluent.kafka.serializers.KafkaAvroSerializer",
            "kafka-producer-config.compression-type=snappy",
            "kafka-producer-config.acks=all",
            "kafka-producer-config.batch-size=16384",
            "kafka-producer-config.batch-size-boost-factor=100",
            "kafka-producer-config.linger-ms=5",
            "kafka-producer-config.request-timeout-ms=60000",
            "kafka-producer-config.retry-count=5",
        )
    }
}
