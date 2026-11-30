package com.ilyasse.foodordering.order.application.outbox.restaurantapproval

import com.ilyasse.foodordering.order.application.port.output.messaging.restaurantapproval.RestaurantApprovalRequestPublisher
import com.ilyasse.foodordering.outbox.OutboxScheduler
import com.ilyasse.foodordering.outbox.OutboxStatus
import com.ilyasse.foodordering.saga.SagaStatus
import org.slf4j.LoggerFactory
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional

/** Sends the unsent requests of the restaurant approval outbox, then marks each one as sent or failed. */
@Component
class RestaurantApprovalOutboxRelay(
    private val restaurantApprovalOutbox: RestaurantApprovalOutbox,
    private val restaurantApprovalRequestPublisher: RestaurantApprovalRequestPublisher
) : OutboxScheduler {

    private val logger = LoggerFactory.getLogger(javaClass)

    @Transactional
    @Scheduled(fixedDelayString = "\${order-service.outbox-scheduler-fixed-rate}", initialDelayString = "\${order-service.outbox-scheduler-initial-delay}")
    override fun processOutboxMessage() {
        restaurantApprovalOutbox.findByOutboxStatusAndSagaStatus(
            OutboxStatus.STARTED,
            SagaStatus.PROCESSING
        )?.let { messages ->
            logger.info("received {} outbox message with ids {}", messages.size, messages.map { it.id }.joinToString(","))
            messages.forEach { message -> restaurantApprovalRequestPublisher.publish(message, this::updateOutboxStatus) }
            logger.info("{} RestaurantApprovalOutboxMessage sent to message bus ", messages.size)
        }
    }

    fun updateOutboxStatus(restaurantApprovalOutboxMessage: RestaurantApprovalOutboxMessage, outboxStatus: OutboxStatus) {
        restaurantApprovalOutboxMessage.outboxStatus = outboxStatus
        restaurantApprovalOutbox.save(restaurantApprovalOutboxMessage)
        logger.info("RestaurantApprovalOutboxMessage is updated with outbox status {}", outboxStatus.name)
    }
}
