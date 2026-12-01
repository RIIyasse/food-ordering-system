package com.ilyasse.foodordering.customer.application.port.output.persistence

import com.ilyasse.foodordering.common.domain.valueobject.CustomerId
import com.ilyasse.foodordering.customer.domain.entity.Customer

interface CustomerRepository {
    fun save(customer: Customer): Customer
    fun findById(customerId: CustomerId): Customer?
    fun delete(customerId: CustomerId)
}
