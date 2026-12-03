package com.ilyasse.foodordering.customer.application.port.output.persistence

import com.ilyasse.foodordering.common.domain.valueobject.CustomerId
import com.ilyasse.foodordering.customer.domain.entity.Customer

interface CustomerRepository {
    /** Fails (optimistic lock) when [customer] was changed by another transaction since it was read. */
    fun save(customer: Customer): Customer
    fun findById(customerId: CustomerId): Customer?

    /** Fails (optimistic lock) when [customer] was changed by another transaction since it was read. */
    fun delete(customer: Customer)
}
