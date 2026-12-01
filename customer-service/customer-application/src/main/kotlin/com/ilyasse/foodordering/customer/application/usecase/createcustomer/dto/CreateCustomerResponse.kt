package com.ilyasse.foodordering.customer.application.usecase.createcustomer.dto

import java.util.UUID

data class CreateCustomerResponse(
    val customerId: UUID,
    val message: String,
)
