package com.ilyasse.foodordering.customer.domain.event

import com.ilyasse.foodordering.common.domain.ddd.event.DomainEvent
import com.ilyasse.foodordering.common.domain.valueobject.CustomerId
import com.ilyasse.foodordering.customer.domain.entity.Customer
import java.util.UUID
import kotlin.time.Clock
import kotlin.time.Instant

/** A change to a customer. Each one is published to the other services, which keep a copy of the customer. */
sealed class CustomerEvent(val customer: Customer) : DomainEvent<CustomerId> {
    override val aggregateId: CustomerId = customer.id
    override val eventId: UUID = UUID.randomUUID()
    override val occuredAt: Instant = Clock.System.now()
}

class CustomerCreatedEvent(customer: Customer) : CustomerEvent(customer)

class CustomerUpdatedEvent(customer: Customer) : CustomerEvent(customer)

class CustomerDeletedEvent(customer: Customer) : CustomerEvent(customer)
