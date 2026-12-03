package com.ilyasse.foodordering.restaurant.application.outbox.order

import com.ilyasse.foodordering.outbox.OutboxRelayProperties
import com.ilyasse.foodordering.outbox.OutboxScheduler
import com.ilyasse.foodordering.outbox.OutboxStatus
import com.ilyasse.foodordering.outbox.awaitSends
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
 * consumers are idempotent.
 */
@Component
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

    /** Records whether the message reached the message bus. STARTED (not sent at all) leaves the row as it is. */
    fun updateOutboxStatus(orderOutboxMessage: OrderOutboxMessage, outboxStatus: OutboxStatus) {
        if (outboxStatus == OutboxStatus.STARTED) return
        orderOutbox.save(orderOutboxMessage.copy(outboxStatus = outboxStatus))
        logger.info("OrderOutboxMessage is updated with outbox status {}", outboxStatus.name)
    }
}
