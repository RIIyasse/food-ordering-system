package com.ilyasse.foodordering.order.application.usecase.createorder.dto

import jakarta.validation.Valid
import jakarta.validation.constraints.NotEmpty
import jakarta.validation.constraints.NotNull
import java.math.BigDecimal
import java.util.UUID

/**
 * Input of the "create order" use case, as sent by the customer.
 * It carries no order id: the Order aggregate generates its own. Mapping to domain objects is done in CreateOrderMapper.kt.
 */
data class CreateOrderCommand(
    @field:NotNull val customerId: UUID,
    @field:NotNull val restaurantId: UUID,
    @field:NotNull val price: BigDecimal,
    @field:NotEmpty val items: List<@Valid OrderItemDTO>,
    @field:NotNull @field:Valid val address: StreetAddressDTO,
    val orderNotes : String? = null
)
