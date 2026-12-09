package com.ilyasse.foodordering.restaurant.bootstrap

import org.assertj.core.api.Assertions.assertThat
import org.flywaydb.core.Flyway
import org.junit.jupiter.api.Test
import org.testcontainers.junit.jupiter.Container
import org.testcontainers.junit.jupiter.Testcontainers
import org.testcontainers.postgresql.PostgreSQLContainer
import java.util.UUID

/**
 * V3 on a database the previous release used: the responses already in order_outbox are copied to order_saga, one per
 * saga, so a request delivered again after the switch is still answered from there.
 */
@Testcontainers(disabledWithoutDocker = true)
class OrderSagaMigrationIT {

    @Test
    fun `copies one response per saga, the oldest`() {
        flyway("2").migrate()
        val approved = UUID.randomUUID()
        val rejected = UUID.randomUUID()
        // A response sent (COMPLETED), and a second one of the same saga written later, waiting for the relay (STARTED).
        insertOutboxRow(approved, "APPROVED", "COMPLETED", "2026-12-01T10:00:00Z")
        insertOutboxRow(approved, "REJECTED", "STARTED", "2026-12-01T11:00:00Z")
        insertOutboxRow(rejected, "REJECTED", "FAILED", "2026-12-01T10:00:00Z")

        flyway("3").migrate()

        val rows = postgres.createConnection("").use { connection ->
            connection.createStatement().use { statement ->
                statement.executeQuery("SELECT saga_id, approval_status FROM restaurant.order_saga").use { result ->
                    buildList {
                        while (result.next()) add(result.getObject("saga_id", UUID::class.java) to result.getString("approval_status"))
                    }
                }
            }
        }
        assertThat(rows).containsExactlyInAnyOrder(approved to "APPROVED", rejected to "REJECTED")
    }

    private fun flyway(target: String): Flyway = Flyway.configure()
        .dataSource(postgres.jdbcUrl, postgres.username, postgres.password)
        .schemas("restaurant")
        .defaultSchema("restaurant")
        .locations("classpath:db/migration")
        .target(target)
        .load()

    private fun insertOutboxRow(sagaId: UUID, approvalStatus: String, outboxStatus: String, createdAt: String) {
        postgres.createConnection("").use { connection ->
            connection.prepareStatement(
                """
                INSERT INTO restaurant.order_outbox (id, saga_id, created_at, type, payload, outbox_status, approval_status, version)
                VALUES (gen_random_uuid(), ?, ?::timestamptz, 'OrderProcessingSaga', ?::jsonb,
                        ?::restaurant.outbox_status, ?::restaurant.approval_status, 0)
                """
            ).use { statement ->
                statement.setObject(1, sagaId)
                statement.setString(2, createdAt)
                statement.setString(3, """{"orderApprovalStatus": "$approvalStatus"}""")
                statement.setString(4, outboxStatus)
                statement.setString(5, approvalStatus)
                statement.executeUpdate()
            }
        }
    }

    companion object {
        @Container
        @JvmStatic
        val postgres: PostgreSQLContainer = PostgreSQLContainer("postgres:18-alpine")
    }
}
