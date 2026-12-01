package com.ilyasse.foodordering.customer.application.usecase.updatecustomer.dto

import jakarta.validation.constraints.NotBlank
import java.util.UUID

/** Input of the "update customer" use case: the customer's new names, all of them. */
data class UpdateCustomerCommand(
    val customerId: UUID,
    @field:NotBlank val username: String,
    @field:NotBlank val firstName: String,
    @field:NotBlank val lastName: String,
)
