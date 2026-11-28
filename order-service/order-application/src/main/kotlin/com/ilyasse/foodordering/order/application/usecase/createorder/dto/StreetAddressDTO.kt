package com.ilyasse.foodordering.order.application.usecase.createorder.dto

import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Size

data class StreetAddressDTO(
    @field:NotNull @field:Size(max = 50) val street: String,
    @field:NotNull @field:Size(max = 50) val city: String,
    @field:NotNull @field:Size(max = 10) val postalCode: String,
)
