package com.ilyasse.foodordering.customer.domain.event

import com.ilyasse.foodordering.common.domain.ddd.event.DomainEvent
import com.ilyasse.foodordering.common.domain.valueobject.CustomerId
import com.ilyasse.foodordering.customer.domain.entity.Customer
import java.util.UUID
import kotlin.time.Clock
import kotlin.time.Instant

/**
 * A change to a customer. Each one is published to the other services, which keep a copy of the customer.
 *
 * [customerVersion] is the customer's version after the change: the other services keep a copy only if it is newer
 * than theirs, so a late or repeated event never brings old values back.
 */
sealed class CustomerEvent(val customer: Customer, val customerVersion: Long) : DomainEvent<CustomerId> {
    override val aggregateId: CustomerId = customer.id
    override val eventId: UUID = UUID.randomUUID()
    override val occuredAt: Instant = Clock.System.now()
}

/** A new customer is stored at its first version. */
class CustomerCreatedEvent(customer: Customer) : CustomerEvent(customer, customer.version)

/** Saving the change increments the stored version. */
class CustomerUpdatedEvent(customer: Customer) : CustomerEvent(customer, customer.version + 1)

/** The last version: newer than any update, so no late update can bring the customer back. */
class CustomerDeletedEvent(customer: Customer) : CustomerEvent(customer, customer.version + 1)
