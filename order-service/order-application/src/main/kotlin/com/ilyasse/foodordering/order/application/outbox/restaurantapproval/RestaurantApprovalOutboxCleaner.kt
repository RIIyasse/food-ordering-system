package com.ilyasse.foodordering.order.application.outbox.restaurantapproval

import com.ilyasse.foodordering.outbox.OutboxScheduler
import com.ilyasse.foodordering.outbox.OutboxStatus
import com.ilyasse.foodordering.saga.SagaStatus
import org.slf4j.LoggerFactory
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component

/** Deletes, every midnight, the sent restaurant approval outbox rows of the sagas that are over. */
@Component
class RestaurantApprovalOutboxCleaner(
    private val restaurantApprovalOutbox: RestaurantApprovalOutbox
) : OutboxScheduler {

    private val logger = LoggerFactory.getLogger(javaClass)

    @Scheduled(cron = "@midnight")
    override fun processOutboxMessage() {
        val sagaStatusToDelete = arrayOf(SagaStatus.SUCCEEDED, SagaStatus.FAILED, SagaStatus.COMPENSATED)
        restaurantApprovalOutbox.findByOutboxStatusAndSagaStatus(OutboxStatus.COMPLETED, *sagaStatusToDelete)
            ?.let { messages ->
                logger.info(
                    "Received {} RestaurantApprovalOutboxMessage for clean up. The payload {}",
                    messages.size,
                    messages.joinToString("\n") { it.payload }
                )
                restaurantApprovalOutbox.delete(OutboxStatus.COMPLETED, *sagaStatusToDelete)
                logger.info("{} RestaurantApprovalOutboxMessage deleted for clean up", messages.size)
            }
    }
}
