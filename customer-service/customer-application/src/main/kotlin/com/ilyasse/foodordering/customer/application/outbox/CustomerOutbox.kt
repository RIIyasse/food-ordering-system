package com.ilyasse.foodordering.customer.application.outbox

import com.ilyasse.foodordering.customer.application.port.output.persistence.CustomerOutboxRepository
import com.ilyasse.foodordering.customer.domain.event.CustomerEvent
import com.ilyasse.foodordering.outbox.OutboxStatus
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

/** The customer outbox: the changes to customers waiting to be sent to the other services. */
@Component
class CustomerOutbox(private val customerOutboxRepository: CustomerOutboxRepository) {

    private val logger = LoggerFactory.getLogger(javaClass)

    /** Oldest first. */
    @Transactional(readOnly = true)
    fun findByOutboxStatus(outboxStatus: OutboxStatus): List<CustomerOutboxMessage> =
        customerOutboxRepository.findByOutboxStatus(outboxStatus)

    /**
     * The oldest rows to send, locked for the relay's transaction (FOR UPDATE SKIP LOCKED): another instance's relay
     * skips them. MANDATORY: without the caller's transaction the locks would end as soon as they are taken.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    fun claim(outboxStatus: OutboxStatus, limit: Int): List<CustomerOutboxMessage> =
        customerOutboxRepository.claim(outboxStatus, limit)

    @Transactional
    fun save(customerOutboxMessage: CustomerOutboxMessage) {
        customerOutboxRepository.save(customerOutboxMessage)
        logger.info("CustomerOutboxMessage saved with outbox id: {}", customerOutboxMessage.id)
    }

    @Transactional
    fun delete(outboxStatus: OutboxStatus) = customerOutboxRepository.deleteByOutboxStatus(outboxStatus)

    /**
     * Adds a STARTED row carrying [event]. Called in the transaction that changes the customer, so the change and
     * its event are committed, or rolled back, together.
     */
    @Transactional
    fun addEvent(event: CustomerEvent) {
        save(
            CustomerOutboxMessage(
                id = UUID.randomUUID(),
                createdAt = event.occuredAt,
                processedAt = null,
                payload = event.toCustomerEventPayload(),
                outboxStatus = OutboxStatus.STARTED,
            )
        )
    }
}
