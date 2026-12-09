package com.ilyasse.foodordering.restaurant.application.outbox.order

import com.ilyasse.foodordering.outbox.ConditionalOnOutboxRelay
import com.ilyasse.foodordering.outbox.OutboxRelayProperties
import com.ilyasse.foodordering.outbox.OutboxScheduler
import com.ilyasse.foodordering.outbox.OutboxStatus
import com.ilyasse.foodordering.outbox.awaitSends
import com.ilyasse.foodordering.outbox.nextAttempt
import com.ilyasse.foodordering.restaurant.application.port.output.messaging.order.RestaurantApprovalResponsePublisher
import org.slf4j.LoggerFactory
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional

/**
 * Sends the unsent approval responses of the order outbox, then marks each one as sent or failed.
 *
 * One run is one transaction: it claims the oldest STARTED rows (FOR UPDATE SKIP LOCKED, so another instance's relay
 * skips them), sends them together, waits for Kafka's acknowledgements (`outbox-relay.send-timeout`) and records the
 * results before committing. Two instances never send the same row, and a sent row is never STARTED again. If the
 * instance stops before the commit, the rows are STARTED again and the next run, on any instance, sends them: the
 * consumers are idempotent. A row Kafka does not acknowledge stays STARTED and is sent again on the next run, until
 * `outbox-relay.max-attempts` sends have failed: it is then FAILED, for someone to look at.
 */
@Component
@ConditionalOnOutboxRelay
class OrderOutboxRelay(
    private val orderOutbox: OrderOutbox,
    private val restaurantApprovalResponsePublisher: RestaurantApprovalResponsePublisher,
    private val outboxRelayProperties: OutboxRelayProperties,
) : OutboxScheduler {

    private val logger = LoggerFactory.getLogger(javaClass)

    @Transactional
    @Scheduled(
        fixedRateString = "\${restaurant-service.outbox-scheduler-fixed-rate}",
        initialDelayString = "\${restaurant-service.outbox-scheduler-initial-delay}",
    )
    override fun processOutboxMessage() {
        val messages = orderOutbox.claim(OutboxStatus.STARTED, outboxRelayProperties.batchSize)
        if (messages.isEmpty()) return

        logger.info("claimed {} outbox message with ids {}", messages.size, messages.joinToString(",") { it.id.toString() })
        val sends = messages.map { message -> message to restaurantApprovalResponsePublisher.publish(message) }
        val results = awaitSends(sends, outboxRelayProperties.sendTimeout) { it.id }
        results.forEach { (message, outboxStatus) -> updateOutboxStatus(message, outboxStatus) }
        logger.info("{} of {} OrderOutboxMessage sent to message bus", results.count { it.second == OutboxStatus.COMPLETED }, messages.size)
    }

    /**
     * Records the result of one send ([outboxStatus]: COMPLETED or FAILED). A failed send leaves the row STARTED, with
     * one more attempt, for the next run; after `outbox-relay.max-attempts` the row is FAILED and no longer sent.
     */
    fun updateOutboxStatus(orderOutboxMessage: OrderOutboxMessage, outboxStatus: OutboxStatus) {
        val next = nextAttempt(outboxStatus, orderOutboxMessage.attempts, outboxRelayProperties.maxAttempts)
        orderOutbox.save(orderOutboxMessage.copy(outboxStatus = next.outboxStatus, attempts = next.attempts))
        if (next.outboxStatus == OutboxStatus.FAILED) {
            logger.error("OrderOutboxMessage {} not sent after {} attempts: FAILED, the relay stops sending it", orderOutboxMessage.id, next.attempts)
        } else {
            logger.info("OrderOutboxMessage {} is updated with outbox status {} after {} attempts", orderOutboxMessage.id, next.outboxStatus, next.attempts)
        }
    }
}
