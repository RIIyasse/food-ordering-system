package com.ilyasse.foodordering.order.domain.core.valueobject

import java.util.UUID

data class StreetAddress(
    val street: String,
    val city: String,
    val postalCode: String
) {
}