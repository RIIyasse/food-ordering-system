package com.ilyasse.foodordering.restaurant.application.outbox.scheduler

import com.ilyasse.foodordering.outbox.OutboxScheduler
import com.ilyasse.foodordering.outbox.OutboxStatus
import org.slf4j.LoggerFactory
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional

/** Deletes the outbox messages already published (COMPLETED), once a day. */
@Component
class OrderOutboxCleanerScheduler(private val orderOutboxHelper: OrderOutboxHelper) : OutboxScheduler {

    private val logger = LoggerFactory.getLogger(javaClass)

    @Transactional
    @Scheduled(cron = "@midnight")
    override fun processOutboxMessage() {
        val outboxMessages = orderOutboxHelper.getOrderOutboxMessageByOutboxStatus(OutboxStatus.COMPLETED)
        if (outboxMessages.isEmpty()) return

        logger.info("Received {} OrderOutboxMessage for clean-up!", outboxMessages.size)
        orderOutboxHelper.deleteOrderOutboxMessageByOutboxStatus(OutboxStatus.COMPLETED)
        logger.info("Deleted {} OrderOutboxMessage!", outboxMessages.size)
    }
}
