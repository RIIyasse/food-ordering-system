package com.ilyasse.foodordering.restaurant.application.outbox.order

import com.ilyasse.foodordering.outbox.ConditionalOnOutboxRelay
import com.ilyasse.foodordering.outbox.OutboxScheduler
import com.ilyasse.foodordering.outbox.OutboxStatus
import org.slf4j.LoggerFactory
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component

/** Deletes, every midnight, the order outbox rows already sent (COMPLETED). */
@Component
@ConditionalOnOutboxRelay
class OrderOutboxCleaner(private val orderOutbox: OrderOutbox) : OutboxScheduler {

    private val logger = LoggerFactory.getLogger(javaClass)

    @Scheduled(cron = "@midnight")
    override fun processOutboxMessage() {
        val messages = orderOutbox.findByOutboxStatus(OutboxStatus.COMPLETED)
        if (messages.isEmpty()) return

        logger.info("Received {} OrderOutboxMessage for clean up", messages.size)
        orderOutbox.delete(OutboxStatus.COMPLETED)
        logger.info("{} OrderOutboxMessage deleted for clean up", messages.size)
    }
}
