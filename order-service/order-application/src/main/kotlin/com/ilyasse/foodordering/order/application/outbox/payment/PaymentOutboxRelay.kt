package com.ilyasse.foodordering.order.application.outbox.payment

import com.ilyasse.foodordering.order.application.port.output.messaging.payment.PaymentRequestPublisher
import com.ilyasse.foodordering.outbox.OutboxScheduler
import com.ilyasse.foodordering.outbox.OutboxStatus
import com.ilyasse.foodordering.saga.SagaStatus
import org.slf4j.LoggerFactory
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional

/** Sends the unsent payment requests (pay and refund) of the payment outbox, then marks each one as sent or failed. */
@Component
class PaymentOutboxRelay(
    private val paymentOutbox: PaymentOutbox,
    private val paymentRequestPublisher: PaymentRequestPublisher
) : OutboxScheduler {

    private val logger = LoggerFactory.getLogger(javaClass)

    @Transactional
    @Scheduled(fixedDelayString = "\${order-service.outbox-scheduler-fixed-rate}", initialDelayString = "\${order-service.outbox-scheduler-initial-delay}")
    override fun processOutboxMessage() {
        paymentOutbox.findByOutboxStatusAndSagaStatus(
            OutboxStatus.STARTED,
            SagaStatus.STARTED,
            SagaStatus.COMPENSATING
        )?.let { messages ->
            logger.info("received {} outbox message with ids {}", messages.size, messages.map { it.id }.joinToString(","))
            messages.forEach { message -> paymentRequestPublisher.publish(message, this::updateOutboxStatus) }
            logger.info("{} PaymentOutboxMessage sent to message bus ", messages.size)
        }
    }

    fun updateOutboxStatus(paymentOutboxMessage: PaymentOutboxMessage, outboxStatus: OutboxStatus) {
        paymentOutboxMessage.outboxStatus = outboxStatus
        paymentOutbox.save(paymentOutboxMessage)
        logger.info("PaymentOutboxMessage is updated with outbox status {}", outboxStatus.name)
    }
}
