package com.ilyasse.foodordering.customer.application.command.deletecustomer

import com.ilyasse.foodordering.common.domain.result.Result
import com.ilyasse.foodordering.customer.application.CustomerError

/** Input port: removes a customer and tells the other services about it. */
interface DeleteCustomerUseCase {
    /** Fails with [CustomerError.CustomerNotFound]. */
    fun deleteCustomer(deleteCustomerCommand: DeleteCustomerCommand): Result<Unit, CustomerError>
}
