package com.ilyasse.foodordering.outbox

import org.springframework.boot.context.properties.ConfigurationProperties
import java.time.Duration

/**
 * How the outbox relays of a service send their rows (`outbox-relay.*`), the same for all its relays.
 *
 * A run claims at most [batchSize] rows, sends them, and waits at most [sendTimeout] for Kafka to acknowledge them,
 * holding the rows' locks and one database connection meanwhile: keep both small. A row Kafka does not acknowledge
 * stays STARTED for the next run, until [maxAttempts] sends have failed: it is then FAILED, and no longer sent.
 */
@ConfigurationProperties(prefix = "outbox-relay")
data class OutboxRelayProperties(
    val batchSize: Int = 50,
    val sendTimeout: Duration = Duration.ofSeconds(5),
    val maxAttempts: Int = 10,
)
