package com.ilyasse.foodordering.payment.application.outbox.order

import com.ilyasse.foodordering.outbox.OutboxScheduler
import com.ilyasse.foodordering.outbox.OutboxStatus
import com.ilyasse.foodordering.payment.application.port.output.messaging.order.PaymentResponsePublisher
import org.slf4j.LoggerFactory
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional

/** Sends the unsent payment responses of the order outbox, then marks each one as sent or failed. */
@Component
class OrderOutboxRelay(
    private val orderOutbox: OrderOutbox,
    private val paymentResponsePublisher: PaymentResponsePublisher,
) : OutboxScheduler {

    private val logger = LoggerFactory.getLogger(javaClass)

    @Transactional
    @Scheduled(
        fixedRateString = "\${payment-service.outbox-scheduler-fixed-rate}",
        initialDelayString = "\${payment-service.outbox-scheduler-initial-delay}",
    )
    override fun processOutboxMessage() {
        val messages = orderOutbox.findByOutboxStatus(OutboxStatus.STARTED)
        if (messages.isEmpty()) return

        logger.info("received {} outbox message with ids {}", messages.size, messages.joinToString(",") { it.id.toString() })
        messages.forEach { message -> paymentResponsePublisher.publish(message, this::updateOutboxStatus) }
        logger.info("{} OrderOutboxMessage sent to message bus", messages.size)
    }

    /** Callback of the publisher: records whether the response reached the message bus. */
    fun updateOutboxStatus(orderOutboxMessage: OrderOutboxMessage, outboxStatus: OutboxStatus) {
        orderOutbox.save(orderOutboxMessage.copy(outboxStatus = outboxStatus))
        logger.info("OrderOutboxMessage is updated with outbox status {}", outboxStatus.name)
    }
}
