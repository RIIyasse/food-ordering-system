package com.ilyasse.foodordering.common.test

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.springframework.boot.builder.SpringApplicationBuilder
import org.springframework.context.ConfigurableApplicationContext
import org.testcontainers.DockerClientFactory
import org.testcontainers.postgresql.PostgreSQLContainer
import java.util.UUID

/**
 * A restart keeps the data (ADR-0003, rule 1): the service's application runs on an empty database, a row is written,
 * the application stops and runs again on the same database, and the row is still there.
 *
 * It runs the whole application, not only Flyway, so it fails on anything that wipes data at startup: a
 * `spring.sql.init` script dropping the schema, `ddl-auto: create`, a DELETE in the seed data, ...
 *
 * Abstract: JUnit runs its one test once per subclass, one subclass per service in its bootstrap module. Tagged
 * `restart`, so it can move to its own build step later.
 */
@Tag("restart")
abstract class RestartKeepsDataIT(
    /** The service's @SpringBootApplication class. */
    private val application: Class<*>,
    /** The service's schema, as in its datasource URL (`currentSchema`). */
    private val schema: String,
    /** A table of that schema with a uuid `id` column, schema included (`"order".customers`). */
    private val table: String,
    /** Inserts one row into [table]; its only parameter is the row's id. */
    private val insertSql: String,
    /** The Flyway locations to run with: the migrations and the seed data, as the dev profile does. */
    private val flywayLocations: String = "classpath:db/migration,classpath:db/seed-data",
    /** Service-specific arguments that keep the application away from Kafka and other outside services. */
    private val extraArguments: List<String> = emptyList(),
) {

    @Test
    fun `a restart keeps the data`() {
        assumeTrue(DockerClientFactory.instance().isDockerAvailable, "Docker is not running")

        PostgreSQLContainer("postgres:18-alpine")
            // Same connection settings as application.yml: the service's schema, and the enum columns bound as text.
            .withUrlParam("currentSchema", schema)
            .withUrlParam("stringtype", "unspecified")
            .use { database ->
                database.start() // the database (PostgreSQL in Docker), empty

                val id = UUID.randomUUID()

                // First run: Flyway creates the schema, then one row is written. Closing the application stops it.
                runSpringBootApplication(withDatabase = database).use { insertRow(database, id) }

                // Second run on the same database: the restart.
                runSpringBootApplication(withDatabase = database).use {
                    assertThat(rowCount(database, id)).describedAs("rows with id %s after the restart", id).isEqualTo(1)
                }
            }
    }

    /** Runs the service's whole Spring Boot application (Flyway, Hibernate, web server) on [withDatabase]. */
    private fun runSpringBootApplication(withDatabase: PostgreSQLContainer): ConfigurableApplicationContext =
        // Command-line arguments: they win over application.yml (builder properties would not).
        SpringApplicationBuilder(application).run(
            "--spring.datasource.url=${withDatabase.jdbcUrl}",
            "--spring.datasource.username=${withDatabase.username}",
            "--spring.datasource.password=${withDatabase.password}",
            "--spring.flyway.locations=$flywayLocations",
            "--spring.jpa.show-sql=false",
            "--server.port=0",
            *extraArguments.toTypedArray(),
        )

    private fun insertRow(database: PostgreSQLContainer, id: UUID) {
        database.createConnection("").use { connection ->
            connection.prepareStatement(insertSql).use { statement ->
                statement.setObject(1, id)
                statement.executeUpdate()
            }
        }
    }

    private fun rowCount(database: PostgreSQLContainer, id: UUID): Int =
        database.createConnection("").use { connection ->
            connection.prepareStatement("SELECT count(*) FROM $table WHERE id = ?").use { statement ->
                statement.setObject(1, id)
                statement.executeQuery().use { result -> result.next(); result.getInt(1) }
            }
        }
}
