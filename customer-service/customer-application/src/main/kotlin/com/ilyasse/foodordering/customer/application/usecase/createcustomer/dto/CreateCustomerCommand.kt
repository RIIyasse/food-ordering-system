package com.ilyasse.foodordering.customer.application.usecase.createcustomer.dto

import jakarta.validation.constraints.NotBlank

/** Input of the "create customer" use case. It carries no id: the service gives the new customer one. */
data class CreateCustomerCommand(
    @field:NotBlank val username: String,
    @field:NotBlank val firstName: String,
    @field:NotBlank val lastName: String,
)
