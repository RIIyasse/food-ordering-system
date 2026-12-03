package com.ilyasse.foodordering.common.test

import org.springframework.boot.builder.SpringApplicationBuilder
import org.springframework.context.ConfigurableApplicationContext
import org.testcontainers.postgresql.PostgreSQLContainer

/** An empty PostgreSQL in Docker, with the same connection settings as the services' application.yml. Not started. */
internal fun serviceDatabase(schema: String): PostgreSQLContainer =
    PostgreSQLContainer("postgres:18-alpine")
        // The service's schema, and the enum columns bound as text.
        .withUrlParam("currentSchema", schema)
        .withUrlParam("stringtype", "unspecified")

/**
 * Runs a service's whole Spring Boot application (Flyway, Hibernate, web server on a free port) on [database].
 * Closing the returned context stops it.
 */
internal fun runServiceApplication(
    application: Class<*>,
    database: PostgreSQLContainer,
    flywayLocations: String,
    extraArguments: List<String>,
): ConfigurableApplicationContext =
    // Command-line arguments: they win over application.yml (builder properties would not).
    SpringApplicationBuilder(application).run(
        "--spring.datasource.url=${database.jdbcUrl}",
        "--spring.datasource.username=${database.username}",
        "--spring.datasource.password=${database.password}",
        "--spring.flyway.locations=$flywayLocations",
        "--spring.jpa.show-sql=false",
        "--server.port=0",
        "--${NoKafka.BOOTSTRAP_SERVERS}",
        "--${NoKafka.SCHEMA_REGISTRY_URL}",
        *extraArguments.toTypedArray(),
    )
