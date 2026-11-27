package com.ilyasse.foodordering.order.application.port.output.persistence

import com.ilyasse.foodordering.order.domain.entity.Customer
import java.util.UUID

interface CustomerRepository {
    fun findCustomer(customerId: UUID): Customer?
}