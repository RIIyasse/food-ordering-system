package com.ilyasse.foodordering.order.application.port.output.persistence

import com.ilyasse.foodordering.order.domain.entity.Customer
import java.util.UUID

interface CustomerRepository {
    /** The customer, unless order-service does not know it or it was deleted. */
    fun findCustomer(customerId: UUID): Customer?

    /**
     * Inserts [customer] at [version], or replaces an older copy. Returns false, and changes nothing, when the copy is
     * already at [version] or newer (the event came twice, or late).
     */
    fun saveIfNewer(customer: Customer, version: Long): Boolean

    /**
     * Marks the customer deleted at [version], keeping the row (a customer order-service never saw is stored deleted).
     * Returns false, and changes nothing, when the copy is already at [version] or newer.
     */
    fun deleteIfNewer(customer: Customer, version: Long): Boolean
}
