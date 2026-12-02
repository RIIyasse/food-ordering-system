package com.ilyasse.foodordering.customer.bootstrap

import com.ilyasse.foodordering.customer.application.port.output.messaging.CustomerEventPublisher
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.tuple
import org.flywaydb.core.Flyway
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.testcontainers.junit.jupiter.Container
import org.testcontainers.junit.jupiter.Testcontainers
import org.testcontainers.postgresql.PostgreSQLContainer
import java.util.UUID

/**
 * A restart keeps the data (ADR-0003, rule 1): the service started once against an empty database (Flyway applied
 * V1 and the seed data); running Flyway again, as the next start or another replica does, applies nothing and
 * leaves every row where it was.
 */
@SpringBootTest(
    properties = [
        "customer-service.outbox-scheduler-initial-delay=3600000",
        "spring.jpa.show-sql=false",
        // Same locations as the dev profile, so the repeatable seed migration is part of the restart too.
        "spring.flyway.locations=classpath:db/migration,classpath:db/seed-data",
    ]
)
@Testcontainers(disabledWithoutDocker = true)
@DisplayName("Flyway on a restart")
class FlywayRestartIT {

    @Autowired
    private lateinit var flyway: Flyway

    @Autowired
    private lateinit var jdbcClient: JdbcClient

    // Stands in for the Kafka publisher.
    @MockitoBean
    private lateinit var customerEventPublisher: CustomerEventPublisher

    @Test
    fun `the first start applies the schema and the seed data once`() {
        val history = jdbcClient.sql(
            "SELECT version, description, success FROM customer.flyway_schema_history WHERE type = 'SQL' ORDER BY installed_rank"
        ).query { row, _ -> Triple(row.getString("version"), row.getString("description"), row.getBoolean("success")) }
            .list()

        assertThat(history).extracting({ it.first }, { it.second }, { it.third })
            .containsExactly(tuple("1", "init", true), tuple(null, "seed data", true))
    }

    @Test
    fun `a second migration applies nothing and keeps the rows`() {
        val customerId = UUID.randomUUID()
        jdbcClient.sql("INSERT INTO customer.customers(id, username, first_name, last_name) VALUES (?, ?, ?, ?)")
            .params(customerId, "restart_user", "Restart", "User")
            .update()
        val customersBefore = customerCount()

        // A new Flyway with the service's configuration, like the one the next start (or another replica) creates.
        val result = Flyway.configure().configuration(flyway.configuration).load().migrate()

        assertThat(result.migrationsExecuted).isZero()
        assertThat(customerCount()).isEqualTo(customersBefore)
        assertThat(
            jdbcClient.sql("SELECT count(*) FROM customer.customers WHERE id = ?").param(customerId)
                .query(Int::class.java).single()
        ).isEqualTo(1)
    }

    private fun customerCount(): Int =
        jdbcClient.sql("SELECT count(*) FROM customer.customers").query(Int::class.java).single()

    companion object {
        @Container
        @JvmStatic
        val postgres: PostgreSQLContainer = PostgreSQLContainer("postgres:18-alpine")
            // Same connection settings as application.yml: the customer schema, and the enum columns bound as text.
            .withUrlParam("currentSchema", "customer")
            .withUrlParam("stringtype", "unspecified")

        @DynamicPropertySource
        @JvmStatic
        fun datasource(registry: DynamicPropertyRegistry) {
            registry.add("spring.datasource.url", postgres::getJdbcUrl)
            registry.add("spring.datasource.username", postgres::getUsername)
            registry.add("spring.datasource.password", postgres::getPassword)
        }
    }
}
