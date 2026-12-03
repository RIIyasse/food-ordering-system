package com.ilyasse.foodordering.outbox

import org.slf4j.LoggerFactory
import java.time.Duration
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ExecutionException
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

private val logger = LoggerFactory.getLogger("com.ilyasse.foodordering.outbox.OutboxSends")

/**
 * Waits for the sends of one relay run, all of them within [timeout], and returns each message with its new status:
 * the status its send completed with, or FAILED for a send that threw or was not acknowledged in time (Kafka may
 * still deliver it later: the consumers are idempotent).
 *
 * The sends are started before the call, so they travel together and the wait is about one round trip, not one per
 * message. [idOf] names a message in the logs.
 */
fun <M> awaitSends(
    sends: List<Pair<M, CompletableFuture<OutboxStatus>>>,
    timeout: Duration,
    idOf: (M) -> Any,
): List<Pair<M, OutboxStatus>> {
    val deadline = System.nanoTime() + timeout.toNanos()
    return sends.map { (message, send) ->
        val remaining = (deadline - System.nanoTime()).coerceAtLeast(0)
        val status = try {
            send.get(remaining, TimeUnit.NANOSECONDS)
        } catch (e: TimeoutException) {
            logger.error("No acknowledgement within {} for outbox message {}", timeout, idOf(message))
            OutboxStatus.FAILED
        } catch (e: ExecutionException) {
            logger.error("Could not send outbox message {}", idOf(message), e.cause)
            OutboxStatus.FAILED
        }
        message to status
    }
}
