package com.ilyasse.foodordering.customer.application.outbox

import com.ilyasse.foodordering.customer.domain.event.CustomerCreatedEvent
import com.ilyasse.foodordering.customer.domain.event.CustomerDeletedEvent
import com.ilyasse.foodordering.customer.domain.event.CustomerEvent
import com.ilyasse.foodordering.customer.domain.event.CustomerUpdatedEvent
import kotlin.time.toJavaInstant

// Domain event -> outbox payload: the event says what changed, the payload carries the customer's state to the
// other services.

internal fun CustomerEvent.toCustomerEventPayload(): CustomerEventPayload =
    CustomerEventPayload(
        customerId = customer.id.value,
        username = customer.username,
        firstName = customer.firstName,
        lastName = customer.lastName,
        eventType = when (this) {
            is CustomerCreatedEvent -> CustomerEventType.CREATED
            is CustomerUpdatedEvent -> CustomerEventType.UPDATED
            is CustomerDeletedEvent -> CustomerEventType.DELETED
        },
        createdAt = occuredAt.toJavaInstant(),
        version = customerVersion,
    )
