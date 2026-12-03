package com.ilyasse.foodordering.common.test

import com.ilyasse.foodordering.outbox.OutboxStatus
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit.SECONDS

/**
 * Two instances' outbox relays on one table at the same time (ADR-0003, rule 4): each row must be sent once.
 *
 * [publish] stands in for the Kafka publisher. It records which relay sent which message, and acknowledges nothing
 * until both relays have started sending, so the first relay still holds its rows' locks while the second claims its
 * own. With FOR UPDATE SKIP LOCKED the second takes other rows and both batches are acknowledged. With FOR UPDATE
 * alone it would wait behind the first, which would time out (FAILED rows); without a lock it would take the same
 * rows (sent twice).
 */
class TwoRelays {
    private val sends = ConcurrentLinkedQueue<Pair<String, Any>>()
    private val sendingRelays = ConcurrentHashMap.newKeySet<String>()
    private val bothSending = CountDownLatch(2)
    private val acknowledgements = Executors.newCachedThreadPool()

    /** What the mocked publisher returns for the message [messageId]. */
    fun publish(messageId: Any): CompletableFuture<OutboxStatus> {
        val relay = Thread.currentThread().name
        sends += relay to messageId
        if (sendingRelays.add(relay)) bothSending.countDown()
        return CompletableFuture.supplyAsync(
            { if (bothSending.await(10, SECONDS)) OutboxStatus.COMPLETED else OutboxStatus.FAILED },
            acknowledgements,
        )
    }

    /** Runs one relay run ([relayRun]) on each of two threads at once, and waits for both. */
    fun run(relayRun: () -> Unit) {
        val relays = Executors.newFixedThreadPool(2)
        try {
            List(2) { relays.submit(relayRun) }.forEach { it.get(30, SECONDS) }
        } finally {
            relays.shutdownNow()
            acknowledgements.shutdownNow()
        }
    }

    /** The ids of the messages sent, in any order: a message sent twice appears twice. */
    fun sentIds(): List<Any> = sends.map { it.second }

    /** How many messages each relay sent. */
    fun sentPerRelay(): Collection<Int> = sends.groupingBy { it.first }.eachCount().values
}
