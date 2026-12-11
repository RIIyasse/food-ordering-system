package com.ilyasse.foodordering.customer.application.command.updatecustomer

import com.ilyasse.foodordering.common.domain.result.Result
import com.ilyasse.foodordering.customer.application.CustomerError

import jakarta.validation.Valid

/** Input port: changes the names of a customer and tells the other services about it. */
interface UpdateCustomerUseCase {
    /** Fails with [CustomerError.CustomerNotFound]. */
    fun updateCustomer(@Valid updateCustomerCommand: UpdateCustomerCommand): Result<Unit, CustomerError>
}
