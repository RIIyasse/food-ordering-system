package com.ilyasse.foodordering.payment.bootstrap

import org.assertj.core.api.Assertions.assertThat
import org.flywaydb.core.Flyway
import org.junit.jupiter.api.Test
import org.testcontainers.junit.jupiter.Container
import org.testcontainers.junit.jupiter.Testcontainers
import org.testcontainers.postgresql.PostgreSQLContainer
import java.util.UUID

/**
 * V3 on a database the previous release used: the responses already in order_outbox are copied to order_saga, one per
 * saga and payment status, so a request delivered again after the switch is still answered from there.
 */
@Testcontainers(disabledWithoutDocker = true)
class OrderSagaMigrationIT {

    @Test
    fun `copies one response per saga and payment status, the oldest`() {
        flyway("2").migrate()
        val paid = UUID.randomUUID()
        val paidAndRefunded = UUID.randomUUID()
        // A response sent (COMPLETED) and the same one sent again later, then waiting for the relay (STARTED).
        insertOutboxRow(paid, "COMPLETED", "COMPLETED", "2026-12-01T10:00:00Z", price = "1.00")
        insertOutboxRow(paid, "COMPLETED", "STARTED", "2026-12-01T11:00:00Z", price = "2.00")
        insertOutboxRow(paidAndRefunded, "COMPLETED", "COMPLETED", "2026-12-01T10:00:00Z", price = "3.00")
        insertOutboxRow(paidAndRefunded, "CANCELLED", "FAILED", "2026-12-01T12:00:00Z", price = "3.00")

        flyway("3").migrate()

        val rows = postgres.createConnection("").use { connection ->
            connection.createStatement().use { statement ->
                statement.executeQuery(
                    "SELECT saga_id, payment_status, payload->>'price' AS price FROM payment.order_saga ORDER BY saga_id, payment_status"
                ).use { result ->
                    buildList {
                        while (result.next()) {
                            add(Triple(result.getObject("saga_id", UUID::class.java), result.getString("payment_status"), result.getString("price")))
                        }
                    }
                }
            }
        }
        assertThat(rows).containsExactlyInAnyOrder(
            Triple(paid, "COMPLETED", "1.00"),
            Triple(paidAndRefunded, "COMPLETED", "3.00"),
            Triple(paidAndRefunded, "CANCELLED", "3.00"),
        )
    }

    private fun flyway(target: String): Flyway = Flyway.configure()
        .dataSource(postgres.jdbcUrl, postgres.username, postgres.password)
        .schemas("payment")
        .defaultSchema("payment")
        .locations("classpath:db/migration")
        .target(target)
        .load()

    private fun insertOutboxRow(sagaId: UUID, paymentStatus: String, outboxStatus: String, createdAt: String, price: String) {
        postgres.createConnection("").use { connection ->
            connection.prepareStatement(
                """
                INSERT INTO payment.order_outbox (id, saga_id, created_at, type, payload, outbox_status, payment_status, version)
                VALUES (gen_random_uuid(), ?, ?::timestamptz, 'OrderProcessingSaga', ?::jsonb,
                        ?::payment.outbox_status, ?::payment.payment_status, 0)
                """
            ).use { statement ->
                statement.setObject(1, sagaId)
                statement.setString(2, createdAt)
                statement.setString(3, """{"price": "$price", "paymentStatus": "$paymentStatus"}""")
                statement.setString(4, outboxStatus)
                statement.setString(5, paymentStatus)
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
