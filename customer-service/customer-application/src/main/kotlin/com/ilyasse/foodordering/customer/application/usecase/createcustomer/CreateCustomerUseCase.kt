package com.ilyasse.foodordering.customer.application.usecase.createcustomer

import com.ilyasse.foodordering.customer.application.usecase.createcustomer.dto.CreateCustomerCommand
import com.ilyasse.foodordering.customer.application.usecase.createcustomer.dto.CreateCustomerResponse
import jakarta.validation.Valid

/** Input port: registers a new customer and tells the other services about it. */
interface CreateCustomerUseCase {
    fun createCustomer(@Valid createCustomerCommand: CreateCustomerCommand): CreateCustomerResponse
}
