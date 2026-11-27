package com.ilyasse.foodordering.order.application.ports.output.repository

import com.ilyasse.foodordering.order.domain.entity.Customer
import java.util.UUID

interface CustomerRepository {
    fun findCustomer(customerId: UUID): Customer?
}