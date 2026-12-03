package com.ilyasse.foodordering.customer.application.outbox

import java.time.Instant
import java.util.UUID

/** What happened to the customer. */
enum class CustomerEventType { CREATED, UPDATED, DELETED }

/**
 * A change to a customer for the other services, as stored in the customer outbox (a JSON column): the customer's
 * values after the change (its last values for a [CustomerEventType.DELETED]).
 * [createdAt] is a java.time.Instant, not kotlin.time.Instant: Jackson reads and writes java.time types natively.
 * [version] is the customer's version after the change (0 in the rows written before versions existed).
 */
data class CustomerEventPayload(
    val customerId: UUID,
    val username: String,
    val firstName: String,
    val lastName: String,
    val eventType: CustomerEventType,
    val createdAt: Instant,
    val version: Long = 0,
)
