package com.ilyasse.foodordering.customer.application.command.createcustomer

import com.ilyasse.foodordering.common.domain.result.Result
import com.ilyasse.foodordering.customer.application.CustomerError

import jakarta.validation.Valid

/** Input port: registers a new customer and tells the other services about it. */
interface CreateCustomerUseCase {
    fun createCustomer(@Valid createCustomerCommand: CreateCustomerCommand): Result<CreateCustomerResponse, CustomerError>
}
