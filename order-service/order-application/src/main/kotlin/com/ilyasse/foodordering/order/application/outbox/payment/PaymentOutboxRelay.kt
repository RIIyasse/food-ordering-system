package com.ilyasse.foodordering.order.application.outbox.payment

import com.ilyasse.foodordering.order.application.port.output.messaging.payment.PaymentRequestPublisher
import com.ilyasse.foodordering.outbox.OutboxRelayProperties
import com.ilyasse.foodordering.outbox.OutboxScheduler
import com.ilyasse.foodordering.outbox.OutboxStatus
import com.ilyasse.foodordering.outbox.awaitSends
import com.ilyasse.foodordering.outbox.nextAttempt
import com.ilyasse.foodordering.saga.SagaStatus
import org.slf4j.LoggerFactory
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional

/**
 * Sends the unsent payment requests (pay and refund) of the payment outbox, then marks each one as sent or failed.
 *
 * One run is one transaction: it claims the oldest STARTED rows (FOR UPDATE SKIP LOCKED, so another instance's relay
 * skips them), sends them together, waits for Kafka's acknowledgements (`outbox-relay.send-timeout`) and records the
 * results before committing. Two instances never send the same row, and a sent row is never STARTED again. If the
 * instance stops before the commit, the rows are STARTED again and the next run, on any instance, sends them: the
 * consumers are idempotent. A row Kafka does not acknowledge stays STARTED and is sent again on the next run, until
 * `outbox-relay.max-attempts` sends have failed: it is then FAILED, for someone to look at.
 */
@Component
class PaymentOutboxRelay(
    private val paymentOutbox: PaymentOutbox,
    private val paymentRequestPublisher: PaymentRequestPublisher,
    private val outboxRelayProperties: OutboxRelayProperties,
) : OutboxScheduler {

    private val logger = LoggerFactory.getLogger(javaClass)

    @Transactional
    @Scheduled(fixedDelayString = "\${order-service.outbox-scheduler-fixed-rate}", initialDelayString = "\${order-service.outbox-scheduler-initial-delay}")
    override fun processOutboxMessage() {
        val messages = paymentOutbox.claim(OutboxStatus.STARTED, outboxRelayProperties.batchSize, SagaStatus.STARTED, SagaStatus.COMPENSATING)
        if (messages.isEmpty()) return

        logger.info("claimed {} outbox message with ids {}", messages.size, messages.joinToString(",") { it.id.toString() })
        val sends = messages.map { message -> message to paymentRequestPublisher.publish(message) }
        val results = awaitSends(sends, outboxRelayProperties.sendTimeout) { it.id }
        results.forEach { (message, outboxStatus) -> updateOutboxStatus(message, outboxStatus) }
        logger.info("{} of {} PaymentOutboxMessage sent to message bus", results.count { it.second == OutboxStatus.COMPLETED }, messages.size)
    }

    /**
     * Records the result of one send ([outboxStatus]: COMPLETED or FAILED). A failed send leaves the row STARTED, with
     * one more attempt, for the next run; after `outbox-relay.max-attempts` the row is FAILED and no longer sent.
     */
    fun updateOutboxStatus(paymentOutboxMessage: PaymentOutboxMessage, outboxStatus: OutboxStatus) {
        val next = nextAttempt(outboxStatus, paymentOutboxMessage.attempts, outboxRelayProperties.maxAttempts)
        paymentOutboxMessage.outboxStatus = next.outboxStatus
        paymentOutboxMessage.attempts = next.attempts
        paymentOutbox.save(paymentOutboxMessage)
        if (next.outboxStatus == OutboxStatus.FAILED) {
            logger.error("PaymentOutboxMessage {} not sent after {} attempts: FAILED, the relay stops sending it", paymentOutboxMessage.id, next.attempts)
        } else {
            logger.info("PaymentOutboxMessage {} is updated with outbox status {} after {} attempts", paymentOutboxMessage.id, next.outboxStatus, next.attempts)
        }
    }
}
