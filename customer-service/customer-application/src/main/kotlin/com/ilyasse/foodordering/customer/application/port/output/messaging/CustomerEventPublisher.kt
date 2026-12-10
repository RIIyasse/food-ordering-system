package com.ilyasse.foodordering.customer.application.port.output.messaging

import com.ilyasse.foodordering.customer.application.outbox.CustomerEventPayload

/**
 * Output port: publishes a customer event in the transaction that changes the customer, so the change and its event are
 * committed, or rolled back, together. The event reaches the other services after the commit.
 */
interface CustomerEventPublisher {
    fun publish(payload: CustomerEventPayload)
}
