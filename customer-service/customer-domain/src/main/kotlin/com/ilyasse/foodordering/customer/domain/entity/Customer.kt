package com.ilyasse.foodordering.customer.domain.entity

import com.ilyasse.foodordering.common.domain.ddd.AggregateRoot
import com.ilyasse.foodordering.common.domain.valueobject.CustomerId
import com.ilyasse.foodordering.customer.domain.event.CustomerCreatedEvent
import com.ilyasse.foodordering.customer.domain.event.CustomerDeletedEvent
import com.ilyasse.foodordering.customer.domain.event.CustomerUpdatedEvent
import com.ilyasse.foodordering.customer.domain.exception.CustomerDomainException

/**
 * A customer of the food ordering system. customer-service owns it: the other services only keep a copy,
 * updated from the events it publishes (see docs/adr/0001-sync-customer-data.md).
 *
 * Every change goes through [create], [update] or [delete], which check the names and return the event to publish.
 *
 * [version] is the version stored with the customer: 0 when created, one more at each update, which the persistence
 * layer checks and increments (optimistic lock). Each event carries the version its change gives the customer.
 */
class Customer(
    id: CustomerId,
    username: String,
    firstName: String,
    lastName: String,
    val version: Long = 0,
) : AggregateRoot<CustomerId>(id) {

    var username: String = username
        private set
    var firstName: String = firstName
        private set
    var lastName: String = lastName
        private set

    /** A new customer: checks the names and returns the event announcing it. */
    fun create(): CustomerCreatedEvent {
        validate(username, firstName, lastName)
        return CustomerCreatedEvent(this)
    }

    /** Checks the new names, replaces the old ones with them and returns the event announcing the change. */
    fun update(username: String, firstName: String, lastName: String): CustomerUpdatedEvent {
        validate(username, firstName, lastName)
        this.username = username
        this.firstName = firstName
        this.lastName = lastName
        return CustomerUpdatedEvent(this)
    }

    /** The customer is going away: the event carries its last values. */
    fun delete(): CustomerDeletedEvent = CustomerDeletedEvent(this)

    private fun validate(username: String, firstName: String, lastName: String) {
        val blankFields = listOf("username" to username, "firstName" to firstName, "lastName" to lastName)
            .filter { (_, value) -> value.isBlank() }
            .map { (name, _) -> name }
        if (blankFields.isNotEmpty())
            throw CustomerDomainException("Customer ${id.value} has blank fields: ${blankFields.joinToString()}")
    }
}
