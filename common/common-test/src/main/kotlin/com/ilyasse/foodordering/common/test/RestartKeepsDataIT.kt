package com.ilyasse.foodordering.common.test

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.springframework.boot.builder.SpringApplicationBuilder
import org.springframework.context.ConfigurableApplicationContext
import org.testcontainers.DockerClientFactory
import org.testcontainers.postgresql.PostgreSQLContainer
import java.util.UUID

/**
 * A restart keeps the data (ADR-0003, rule 1): the service starts on an empty database, a row is written, the service
 * stops and starts again on the same database, and the row is still there.
 *
 * It runs the whole startup path, not only Flyway, so it fails on anything that wipes data at startup: a
 * `spring.sql.init` script dropping the schema, `ddl-auto: create`, a DELETE in the seed data, ...
 *
 * One subclass per service, in its bootstrap module. Tagged `restart`, so it can move to its own build step later.
 */
@Tag("restart")
@DisplayName("A restart")
abstract class RestartKeepsDataIT(
    /** The service's @SpringBootApplication class. */
    private val application: Class<*>,
    /** The service's schema, as in its datasource URL (`currentSchema`). */
    private val schema: String,
    /** A table of that schema with a uuid `id` column, schema included (`"order".customers`). */
    private val table: String,
    /** Inserts one row into [table]; its only parameter is the row's id. */
    private val insertSql: String,
    /** The Flyway locations to start with: the migrations and the seed data, as the dev profile does. */
    private val flywayLocations: String = "classpath:db/migration,classpath:db/seed-data",
    /** Service-specific arguments that keep the start away from Kafka and other outside services. */
    private val extraArguments: List<String> = emptyList(),
) {

    @Test
    fun `keeps the data written before it`() {
        assumeTrue(DockerClientFactory.instance().isDockerAvailable, "Docker is not running")

        PostgreSQLContainer("postgres:18-alpine")
            // Same connection settings as application.yml: the service's schema, and the enum columns bound as text.
            .withUrlParam("currentSchema", schema)
            .withUrlParam("stringtype", "unspecified")
            .use { postgres ->
                postgres.start()
                val id = UUID.randomUUID()

                start(postgres).use { insertRow(postgres, id) }

                start(postgres).use {
                    assertThat(rowCount(postgres, id)).describedAs("rows with id %s after the restart", id).isEqualTo(1)
                }
            }
    }

    private fun start(postgres: PostgreSQLContainer): ConfigurableApplicationContext =
        // Command-line arguments: they win over application.yml (builder properties would not).
        SpringApplicationBuilder(application).run(
            "--spring.datasource.url=${postgres.jdbcUrl}",
            "--spring.datasource.username=${postgres.username}",
            "--spring.datasource.password=${postgres.password}",
            "--spring.flyway.locations=$flywayLocations",
            "--spring.jpa.show-sql=false",
            "--server.port=0",
            *extraArguments.toTypedArray(),
        )

    private fun insertRow(postgres: PostgreSQLContainer, id: UUID) {
        postgres.createConnection("").use { connection ->
            connection.prepareStatement(insertSql).use { statement ->
                statement.setObject(1, id)
                statement.executeUpdate()
            }
        }
    }

    private fun rowCount(postgres: PostgreSQLContainer, id: UUID): Int =
        postgres.createConnection("").use { connection ->
            connection.prepareStatement("SELECT count(*) FROM $table WHERE id = ?").use { statement ->
                statement.setObject(1, id)
                statement.executeQuery().use { result -> result.next(); result.getInt(1) }
            }
        }
}
