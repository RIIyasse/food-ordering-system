package com.ilyasse.foodordering.customer.application.usecase.deletecustomer

import com.ilyasse.foodordering.common.domain.result.Result
import com.ilyasse.foodordering.customer.application.error.CustomerError
import com.ilyasse.foodordering.customer.application.usecase.deletecustomer.dto.DeleteCustomerCommand

/** Input port: removes a customer and tells the other services about it. */
interface DeleteCustomerUseCase {
    /** Fails with [CustomerError.CustomerNotFound]. */
    fun deleteCustomer(deleteCustomerCommand: DeleteCustomerCommand): Result<Unit, CustomerError>
}
