package com.ilyasse.foodordering.customer.application.outbox

import com.ilyasse.foodordering.customer.application.port.output.messaging.CustomerEventPublisher
import com.ilyasse.foodordering.outbox.OutboxScheduler
import com.ilyasse.foodordering.outbox.OutboxStatus
import org.slf4j.LoggerFactory
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import kotlin.time.Clock

/**
 * Sends the unsent customer events of the outbox, oldest first, then marks each one as sent or failed.
 *
 * A message whose answer has not come back yet is still STARTED and is sent again on the next run: the
 * consumers must be idempotent (order-service upserts the customer on its id).
 */
@Component
class CustomerOutboxRelay(
    private val customerOutbox: CustomerOutbox,
    private val customerEventPublisher: CustomerEventPublisher,
) : OutboxScheduler {

    private val logger = LoggerFactory.getLogger(javaClass)

    @Transactional
    @Scheduled(
        fixedRateString = "\${customer-service.outbox-scheduler-fixed-rate}",
        initialDelayString = "\${customer-service.outbox-scheduler-initial-delay}",
    )
    override fun processOutboxMessage() {
        val messages = customerOutbox.findByOutboxStatus(OutboxStatus.STARTED)
        if (messages.isEmpty()) return

        logger.info("received {} outbox message with ids {}", messages.size, messages.joinToString(",") { it.id.toString() })
        messages.forEach { message -> customerEventPublisher.publish(message, this::updateOutboxStatus) }
        logger.info("{} CustomerOutboxMessage sent to message bus", messages.size)
    }

    /** Callback of the publisher: records whether the event reached the message bus. */
    fun updateOutboxStatus(customerOutboxMessage: CustomerOutboxMessage, outboxStatus: OutboxStatus) {
        customerOutbox.save(customerOutboxMessage.copy(outboxStatus = outboxStatus, processedAt = Clock.System.now()))
        logger.info("CustomerOutboxMessage is updated with outbox status {}", outboxStatus.name)
    }
}
