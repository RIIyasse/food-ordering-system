package com.ilyasse.foodordering.customer.application.usecase.deletecustomer

import com.ilyasse.foodordering.customer.application.usecase.deletecustomer.dto.DeleteCustomerCommand

/** Input port: removes a customer and tells the other services about it. */
interface DeleteCustomerUseCase {
    fun deleteCustomer(deleteCustomerCommand: DeleteCustomerCommand)
}
