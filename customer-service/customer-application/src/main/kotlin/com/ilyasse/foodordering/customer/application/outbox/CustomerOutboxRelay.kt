package com.ilyasse.foodordering.customer.application.outbox

import com.ilyasse.foodordering.customer.application.port.output.messaging.CustomerEventPublisher
import com.ilyasse.foodordering.outbox.OutboxRelayProperties
import com.ilyasse.foodordering.outbox.OutboxScheduler
import com.ilyasse.foodordering.outbox.OutboxStatus
import com.ilyasse.foodordering.outbox.awaitSends
import kotlin.time.Clock
import org.slf4j.LoggerFactory
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional

/**
 * Sends the unsent customer events of the customer outbox, then marks each one as sent or failed.
 *
 * One run is one transaction: it claims the oldest STARTED rows (FOR UPDATE SKIP LOCKED, so another instance's relay
 * skips them), sends them together, waits for Kafka's acknowledgements (`outbox-relay.send-timeout`) and records the
 * results before committing. Two instances never send the same row, and a sent row is never STARTED again. If the
 * instance stops before the commit, the rows are STARTED again and the next run, on any instance, sends them: the
 * consumers are idempotent.
 *
 * Order across instances: one relay sends its rows oldest first, but two instances send different rows at the same
 * time, so two events of one customer can reach the topic in the wrong order. order-service does not check event
 * versions yet (PLAN-0003 task 4): keep customer-service at one replica until it does.
 */
@Component
class CustomerOutboxRelay(
    private val customerOutbox: CustomerOutbox,
    private val customerEventPublisher: CustomerEventPublisher,
    private val outboxRelayProperties: OutboxRelayProperties,
) : OutboxScheduler {

    private val logger = LoggerFactory.getLogger(javaClass)

    @Transactional
    @Scheduled(
        fixedRateString = "\${customer-service.outbox-scheduler-fixed-rate}",
        initialDelayString = "\${customer-service.outbox-scheduler-initial-delay}",
    )
    override fun processOutboxMessage() {
        val messages = customerOutbox.claim(OutboxStatus.STARTED, outboxRelayProperties.batchSize)
        if (messages.isEmpty()) return

        logger.info("claimed {} outbox message with ids {}", messages.size, messages.joinToString(",") { it.id.toString() })
        val sends = messages.map { message -> message to customerEventPublisher.publish(message) }
        val results = awaitSends(sends, outboxRelayProperties.sendTimeout) { it.id }
        results.forEach { (message, outboxStatus) -> updateOutboxStatus(message, outboxStatus) }
        logger.info("{} of {} CustomerOutboxMessage sent to message bus", results.count { it.second == OutboxStatus.COMPLETED }, messages.size)
    }

    /** Records whether the message reached the message bus. STARTED (not sent at all) leaves the row as it is. */
    fun updateOutboxStatus(customerOutboxMessage: CustomerOutboxMessage, outboxStatus: OutboxStatus) {
        if (outboxStatus == OutboxStatus.STARTED) return
        customerOutbox.save(customerOutboxMessage.copy(outboxStatus = outboxStatus, processedAt = Clock.System.now()))
        logger.info("CustomerOutboxMessage is updated with outbox status {}", outboxStatus.name)
    }
}
