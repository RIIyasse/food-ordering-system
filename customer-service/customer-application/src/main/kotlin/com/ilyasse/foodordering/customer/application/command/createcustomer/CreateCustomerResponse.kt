package com.ilyasse.foodordering.customer.application.command.createcustomer

import java.util.UUID

data class CreateCustomerResponse(
    val customerId: UUID,
    val message: String,
)
