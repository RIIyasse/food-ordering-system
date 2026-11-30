package com.ilyasse.foodordering.restaurant.application.outbox.order

import com.ilyasse.foodordering.outbox.OutboxScheduler
import com.ilyasse.foodordering.outbox.OutboxStatus
import com.ilyasse.foodordering.restaurant.application.port.output.messaging.order.RestaurantApprovalResponsePublisher
import org.slf4j.LoggerFactory
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional

/** Sends the unsent approval responses of the order outbox, then marks each one as sent or failed. */
@Component
class OrderOutboxRelay(
    private val orderOutbox: OrderOutbox,
    private val restaurantApprovalResponsePublisher: RestaurantApprovalResponsePublisher,
) : OutboxScheduler {

    private val logger = LoggerFactory.getLogger(javaClass)

    @Transactional
    @Scheduled(
        fixedRateString = "\${restaurant-service.outbox-scheduler-fixed-rate}",
        initialDelayString = "\${restaurant-service.outbox-scheduler-initial-delay}",
    )
    override fun processOutboxMessage() {
        val messages = orderOutbox.findByOutboxStatus(OutboxStatus.STARTED)
        if (messages.isEmpty()) return

        logger.info("received {} outbox message with ids {}", messages.size, messages.joinToString(",") { it.id.toString() })
        messages.forEach { message -> restaurantApprovalResponsePublisher.publish(message, this::updateOutboxStatus) }
        logger.info("{} OrderOutboxMessage sent to message bus", messages.size)
    }

    /** Callback of the publisher: records whether the response reached the message bus. */
    fun updateOutboxStatus(orderOutboxMessage: OrderOutboxMessage, outboxStatus: OutboxStatus) {
        orderOutbox.save(orderOutboxMessage.copy(outboxStatus = outboxStatus))
        logger.info("OrderOutboxMessage is updated with outbox status {}", outboxStatus.name)
    }
}
