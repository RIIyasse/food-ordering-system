package com.ilyasse.foodordering.customer.bootstrap

import org.springframework.boot.autoconfigure.SpringBootApplication
import com.ilyasse.foodordering.kafka.config.data.KafkaConfigData
import com.ilyasse.foodordering.kafka.config.data.KafkaProducerConfigData
import org.springframework.boot.context.properties.ConfigurationPropertiesScan
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.boot.persistence.autoconfigure.EntityScan
import org.springframework.boot.runApplication
import org.springframework.data.jpa.repository.config.EnableJpaRepositories

// The JPA entities and repositories live in customer-adapter-persistence, outside this package.
@EnableJpaRepositories(basePackages = ["com.ilyasse.foodordering.customer.adapter.persistence"])
@EntityScan(basePackages = ["com.ilyasse.foodordering.customer.adapter.persistence"])
// Registers the @ConfigurationProperties classes of the customer modules (CustomerMessagingConfigData), plus the Kafka
// producer settings. Not the whole kafka-config-data package: this service has no consumer, so no kafka-consumer-config.
@ConfigurationPropertiesScan("com.ilyasse.foodordering.customer")
@EnableConfigurationProperties(KafkaConfigData::class, KafkaProducerConfigData::class)
// Also picks up the outbox module's SchedulerConfig (@EnableScheduling) and the Kafka producer.
@SpringBootApplication(scanBasePackages = ["com.ilyasse.foodordering"])
class CustomerServiceApplication

private const val AVRO_SERIALIZABLE_PACKAGES = "org.apache.avro.SERIALIZABLE_PACKAGES"

// Top-level, so Kotlin compiles it to a static main (CustomerServiceApplicationKt), which bootJar uses as entry point.
fun main(args: Array<String>) {
    // Avro 1.12.1+ only instantiates trusted classes. It reads this property once, when Avro first loads,
    // so it must be set before Spring starts. A -D JVM option of the same name takes precedence.
    if (System.getProperty(AVRO_SERIALIZABLE_PACKAGES) == null) {
        System.setProperty(AVRO_SERIALIZABLE_PACKAGES, "com.ilyasse.foodordering.kafka.order.avro.model")
    }
    runApplication<CustomerServiceApplication>(*args)
}
