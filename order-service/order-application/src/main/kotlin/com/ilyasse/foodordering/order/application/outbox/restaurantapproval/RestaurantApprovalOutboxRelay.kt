package com.ilyasse.foodordering.order.application.outbox.restaurantapproval

import com.ilyasse.foodordering.order.application.port.output.messaging.restaurantapproval.RestaurantApprovalRequestPublisher
import com.ilyasse.foodordering.outbox.OutboxRelayProperties
import com.ilyasse.foodordering.outbox.OutboxScheduler
import com.ilyasse.foodordering.outbox.OutboxStatus
import com.ilyasse.foodordering.outbox.awaitSends
import com.ilyasse.foodordering.saga.SagaStatus
import org.slf4j.LoggerFactory
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional

/**
 * Sends the unsent approval requests of the restaurant approval outbox, then marks each one as sent or failed.
 *
 * One run is one transaction: it claims the oldest STARTED rows (FOR UPDATE SKIP LOCKED, so another instance's relay
 * skips them), sends them together, waits for Kafka's acknowledgements (`outbox-relay.send-timeout`) and records the
 * results before committing. Two instances never send the same row, and a sent row is never STARTED again. If the
 * instance stops before the commit, the rows are STARTED again and the next run, on any instance, sends them: the
 * consumers are idempotent.
 */
@Component
class RestaurantApprovalOutboxRelay(
    private val restaurantApprovalOutbox: RestaurantApprovalOutbox,
    private val restaurantApprovalRequestPublisher: RestaurantApprovalRequestPublisher,
    private val outboxRelayProperties: OutboxRelayProperties,
) : OutboxScheduler {

    private val logger = LoggerFactory.getLogger(javaClass)

    @Transactional
    @Scheduled(fixedDelayString = "\${order-service.outbox-scheduler-fixed-rate}", initialDelayString = "\${order-service.outbox-scheduler-initial-delay}")
    override fun processOutboxMessage() {
        val messages = restaurantApprovalOutbox.claim(OutboxStatus.STARTED, outboxRelayProperties.batchSize, SagaStatus.PROCESSING)
        if (messages.isEmpty()) return

        logger.info("claimed {} outbox message with ids {}", messages.size, messages.joinToString(",") { it.id.toString() })
        val sends = messages.map { message -> message to restaurantApprovalRequestPublisher.publish(message) }
        val results = awaitSends(sends, outboxRelayProperties.sendTimeout) { it.id }
        results.forEach { (message, outboxStatus) -> updateOutboxStatus(message, outboxStatus) }
        logger.info("{} of {} RestaurantApprovalOutboxMessage sent to message bus", results.count { it.second == OutboxStatus.COMPLETED }, messages.size)
    }

    /** Records whether the message reached the message bus. STARTED (not sent at all) leaves the row as it is. */
    fun updateOutboxStatus(restaurantApprovalOutboxMessage: RestaurantApprovalOutboxMessage, outboxStatus: OutboxStatus) {
        if (outboxStatus == OutboxStatus.STARTED) return
        restaurantApprovalOutboxMessage.outboxStatus = outboxStatus
        restaurantApprovalOutbox.save(restaurantApprovalOutboxMessage)
        logger.info("RestaurantApprovalOutboxMessage is updated with outbox status {}", outboxStatus.name)
    }
}
