package com.ilyasse.foodordering.customer.application.outbox

import com.ilyasse.foodordering.outbox.ConditionalOnOutboxRelay
import com.ilyasse.foodordering.outbox.OutboxScheduler
import com.ilyasse.foodordering.outbox.OutboxStatus
import org.slf4j.LoggerFactory
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component

/** Deletes, every midnight, the customer outbox rows already sent (COMPLETED). */
@Component
@ConditionalOnOutboxRelay
class CustomerOutboxCleaner(private val customerOutbox: CustomerOutbox) : OutboxScheduler {

    private val logger = LoggerFactory.getLogger(javaClass)

    @Scheduled(cron = "@midnight")
    override fun processOutboxMessage() {
        val messages = customerOutbox.findByOutboxStatus(OutboxStatus.COMPLETED)
        if (messages.isEmpty()) return

        logger.info("Received {} CustomerOutboxMessage for clean up", messages.size)
        customerOutbox.delete(OutboxStatus.COMPLETED)
        logger.info("{} CustomerOutboxMessage deleted for clean up", messages.size)
    }
}
