package com.ilyasse.foodordering.order.bootstrap

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.context.properties.ConfigurationPropertiesScan
import org.springframework.boot.persistence.autoconfigure.EntityScan
import org.springframework.boot.runApplication
import org.springframework.data.jpa.repository.config.EnableJpaRepositories

// The JPA entities and repositories live in order-adapter-persistence, outside this package.
@EnableJpaRepositories(basePackages = ["com.ilyasse.foodordering.order.adapter.persistence"])
@EntityScan(basePackages = ["com.ilyasse.foodordering.order.adapter.persistence"])
// Registers the @ConfigurationProperties classes of every module (OrderMessagingConfigData, the kafka-config-data classes).
@ConfigurationPropertiesScan("com.ilyasse.foodordering")
@SpringBootApplication(scanBasePackages = ["com.ilyasse.foodordering"])
class OrderServiceApplication

private const val AVRO_SERIALIZABLE_PACKAGES = "org.apache.avro.SERIALIZABLE_PACKAGES"

// Top-level, so Kotlin compiles it to a static main (OrderServiceApplicationKt), which bootJar uses as entry point.
fun main(args: Array<String>) {
    // Avro 1.12.1+ only instantiates trusted classes. It reads this property once, when Avro first loads,
    // so it must be set before Spring starts. A -D JVM option of the same name takes precedence.
    if (System.getProperty(AVRO_SERIALIZABLE_PACKAGES) == null) {
        System.setProperty(AVRO_SERIALIZABLE_PACKAGES, "com.ilyasse.foodordering.kafka.order.avro.model")
    }
    runApplication<OrderServiceApplication>(*args)
}
