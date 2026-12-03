package com.ilyasse.foodordering.order.application.usecase.synccustomer.dto

import java.util.UUID

/**
 * A customer as customer-service describes it after a change: the values order-service keeps a copy of, and the
 * customer's [version] after the change.
 */
data class CustomerSnapshot(
    val customerId: UUID,
    val username: String,
    val firstName: String,
    val lastName: String,
    val version: Long,
)
