package com.ilyasse.foodordering.order.application.port.output.persistence

import com.ilyasse.foodordering.common.domain.valueobject.CustomerId
import com.ilyasse.foodordering.order.domain.entity.Customer
import java.util.UUID

interface CustomerRepository {
    fun findCustomer(customerId: UUID): Customer?

    /** Inserts the customer, or replaces the one with the same id: saving the same customer twice keeps one row. */
    fun save(customer: Customer)

    /** Does nothing when there is no such customer. */
    fun delete(customerId: CustomerId)
}
