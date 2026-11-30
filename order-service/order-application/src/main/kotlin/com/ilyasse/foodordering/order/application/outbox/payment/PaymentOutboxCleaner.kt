package com.ilyasse.foodordering.order.application.outbox.payment

import com.ilyasse.foodordering.outbox.OutboxScheduler
import com.ilyasse.foodordering.outbox.OutboxStatus
import com.ilyasse.foodordering.saga.SagaStatus
import org.slf4j.LoggerFactory
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component

/** Deletes, every midnight, the sent payment outbox rows of the sagas that are over. */
@Component
class PaymentOutboxCleaner(
    private val paymentOutbox: PaymentOutbox
) : OutboxScheduler {

    private val logger = LoggerFactory.getLogger(javaClass)

    @Scheduled(cron = "@midnight")
    override fun processOutboxMessage() {
        val sagaStatusToDelete = arrayOf(SagaStatus.SUCCEEDED, SagaStatus.FAILED, SagaStatus.COMPENSATED)
        paymentOutbox.findByOutboxStatusAndSagaStatus(OutboxStatus.COMPLETED, *sagaStatusToDelete)
            ?.let { messages ->
                logger.info(
                    "Received {} PaymentOutboxMessage for clean up. The payload {}",
                    messages.size,
                    messages.joinToString("\n") { it.payload }
                )
                paymentOutbox.delete(OutboxStatus.COMPLETED, *sagaStatusToDelete)
                logger.info("{} PaymentOutboxMessage deleted for clean up", messages.size)
            }
    }
}
