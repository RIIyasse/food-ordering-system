package com.ilyasse.foodordering.customer.application.outbox

import java.time.Instant
import java.util.UUID

/** What happened to the customer. */
enum class CustomerEventType { CREATED, UPDATED, DELETED }

/**
 * A change to a customer for the other services: the customer's values after the change (its last values for a
 * [CustomerEventType.DELETED]). [version] is the customer's version after the change.
 */
data class CustomerEventPayload(
    val customerId: UUID,
    val username: String,
    val firstName: String,
    val lastName: String,
    val eventType: CustomerEventType,
    val createdAt: Instant,
    val version: Long,
)
