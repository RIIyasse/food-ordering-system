package com.ilyasse.foodordering.customer.application.error

import java.util.UUID

/** The expected ways a customer use case can fail. Each one says what went wrong, in words fit for the client. */
sealed interface CustomerError {
    val message: String

    data class CustomerNotFound(val customerId: UUID) : CustomerError {
        override val message: String get() = "Customer with id $customerId not found"
    }
}
