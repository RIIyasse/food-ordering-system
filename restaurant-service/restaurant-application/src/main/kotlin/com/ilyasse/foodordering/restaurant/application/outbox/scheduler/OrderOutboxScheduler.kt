package com.ilyasse.foodordering.restaurant.application.outbox.scheduler

import com.ilyasse.foodordering.outbox.OutboxScheduler
import com.ilyasse.foodordering.outbox.OutboxStatus
import com.ilyasse.foodordering.restaurant.application.port.output.messaging.RestaurantApprovalResponseMessagePublisher
import org.slf4j.LoggerFactory
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional

/** Publishes the approval responses that are still STARTED in the outbox table. */
@Component
class OrderOutboxScheduler(
    private val orderOutboxHelper: OrderOutboxHelper,
    private val restaurantApprovalResponseMessagePublisher: RestaurantApprovalResponseMessagePublisher,
) : OutboxScheduler {

    private val logger = LoggerFactory.getLogger(javaClass)

    @Transactional
    @Scheduled(
        fixedRateString = "\${restaurant-service.outbox-scheduler-fixed-rate}",
        initialDelayString = "\${restaurant-service.outbox-scheduler-initial-delay}",
    )
    override fun processOutboxMessage() {
        val outboxMessages = orderOutboxHelper.getOrderOutboxMessageByOutboxStatus(OutboxStatus.STARTED)
        if (outboxMessages.isEmpty()) return

        logger.info(
            "Received {} OrderOutboxMessage with ids {}, sending to message bus!",
            outboxMessages.size,
            outboxMessages.joinToString(",") { it.id.toString() },
        )
        outboxMessages.forEach { orderOutboxMessage ->
            restaurantApprovalResponseMessagePublisher.publish(orderOutboxMessage, orderOutboxHelper::updateOutboxStatus)
        }
        logger.info("{} OrderOutboxMessage sent to message bus!", outboxMessages.size)
    }
}
