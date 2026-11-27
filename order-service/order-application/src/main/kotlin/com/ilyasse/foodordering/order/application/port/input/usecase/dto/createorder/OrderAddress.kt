package com.ilyasse.foodordering.order.application.port.input.usecase.dto.createorder

import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Size

data class OrderAddress(
    @field:NotNull @field:Size(max = 50) val street: String,
    @field:NotNull @field:Size(max = 10) val postalCode: String,
    @field:NotNull @field:Size(max = 50) val city: String,
)
