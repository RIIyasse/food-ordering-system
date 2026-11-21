package com.ilyasse.foodordering.order.container

import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.boot.context.properties.ConfigurationPropertiesScan
import org.springframework.boot.persistence.autoconfigure.EntityScan
import org.springframework.boot.runApplication
import org.springframework.data.jpa.repository.config.EnableJpaRepositories

// The JPA entities and repositories live in order-dataaccess, outside this package.
@EnableJpaRepositories(basePackages = ["com.ilyasse.foodordering.order.dataaccess"])
@EntityScan(basePackages = ["com.ilyasse.foodordering.order.dataaccess"])
// Registers the @ConfigurationProperties classes of every module (OrderServiceConfigData, the kafka-config-data classes).
@ConfigurationPropertiesScan("com.ilyasse.foodordering")
@SpringBootApplication(scanBasePackages = ["com.ilyasse.foodordering"])
class OrderServiceApplication

// Top-level, so Kotlin compiles it to a static main (OrderServiceApplicationKt), which bootJar uses as entry point.
fun main(args: Array<String>) {
    runApplication<OrderServiceApplication>(*args)
}
