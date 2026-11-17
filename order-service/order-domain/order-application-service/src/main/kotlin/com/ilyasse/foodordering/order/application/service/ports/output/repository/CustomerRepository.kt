package com.ilyasse.foodordering.order.application.service.ports.output.repository

import com.ilyasse.foodordering.order.domain.core.entity.Customer
import java.util.UUID

interface CustomerRepository {
    fun findCustomer(customerID: UUID): Customer?
}