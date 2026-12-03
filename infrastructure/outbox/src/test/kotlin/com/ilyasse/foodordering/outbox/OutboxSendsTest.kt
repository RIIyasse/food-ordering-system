package com.ilyasse.foodordering.outbox

import org.assertj.core.api.Assertions.assertThat
import java.time.Duration
import java.util.concurrent.CompletableFuture
import kotlin.test.Test

class OutboxSendsTest {

    @Test
    fun `each message gets the status its send completed with`() {
        val sends = listOf(
            "a" to CompletableFuture.completedFuture(OutboxStatus.COMPLETED),
            "b" to CompletableFuture.completedFuture(OutboxStatus.FAILED),
            "c" to CompletableFuture.completedFuture(OutboxStatus.STARTED),
        )

        assertThat(awaitSends(sends, Duration.ofSeconds(1)) { it })
            .containsExactly("a" to OutboxStatus.COMPLETED, "b" to OutboxStatus.FAILED, "c" to OutboxStatus.STARTED)
    }

    @Test
    fun `a send that throws is FAILED`() {
        val sends = listOf("a" to CompletableFuture.failedFuture<OutboxStatus>(IllegalStateException("broker down")))

        assertThat(awaitSends(sends, Duration.ofSeconds(1)) { it }).containsExactly("a" to OutboxStatus.FAILED)
    }

    @Test
    fun `sends not acknowledged in time are FAILED, and the timeout is for the whole batch`() {
        val sends = (1..10).map { "m$it" to CompletableFuture<OutboxStatus>() } // never acknowledged

        val start = System.nanoTime()
        val statuses = awaitSends(sends, Duration.ofMillis(200)) { it }
        val elapsed = Duration.ofNanos(System.nanoTime() - start)

        assertThat(statuses.map { it.second }).containsOnly(OutboxStatus.FAILED).hasSize(10)
        // Ten unanswered sends wait 200 ms in all, not 200 ms each.
        assertThat(elapsed).isLessThan(Duration.ofSeconds(1))
    }
}
