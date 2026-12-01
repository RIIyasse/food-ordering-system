package com.ilyasse.foodordering.customer.application.usecase.updatecustomer

import com.ilyasse.foodordering.customer.application.usecase.updatecustomer.dto.UpdateCustomerCommand
import jakarta.validation.Valid

/** Input port: changes the names of a customer and tells the other services about it. */
interface UpdateCustomerUseCase {
    fun updateCustomer(@Valid updateCustomerCommand: UpdateCustomerCommand)
}
