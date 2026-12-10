package com.ilyasse.foodordering.customer.application.usecase.deletecustomer

import com.ilyasse.foodordering.common.domain.result.Result
import com.ilyasse.foodordering.common.domain.valueobject.CustomerId
import com.ilyasse.foodordering.customer.application.error.CustomerError
import com.ilyasse.foodordering.customer.application.outbox.toCustomerEventPayload
import com.ilyasse.foodordering.customer.application.port.output.messaging.CustomerEventPublisher
import com.ilyasse.foodordering.customer.application.port.output.persistence.CustomerRepository
import com.ilyasse.foodordering.customer.application.usecase.deletecustomer.dto.DeleteCustomerCommand
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

/** Deletes the customer and adds its DELETED event in one transaction. */
@Service
internal class DeleteCustomerService(
    private val customerRepository: CustomerRepository,
    private val customerEventPublisher: CustomerEventPublisher,
) : DeleteCustomerUseCase {

    private val logger = LoggerFactory.getLogger(javaClass)

    @Transactional
    override fun deleteCustomer(deleteCustomerCommand: DeleteCustomerCommand): Result<Unit, CustomerError> {
        val customerId = CustomerId(deleteCustomerCommand.customerId)
        val customer = customerRepository.findById(customerId) ?: return customerNotFound(customerId)
        val customerDeletedEvent = customer.delete()
        customerRepository.delete(customer)
        customerEventPublisher.publish(customerDeletedEvent.toCustomerEventPayload())
        logger.info("Customer with id {} is deleted", customerId.value)
        return Result.Ok(Unit)
    }

    private fun customerNotFound(customerId: CustomerId): Result<Nothing, CustomerError> {
        logger.warn("Customer with id {} not found, nothing to delete", customerId.value)
        return Result.Err(CustomerError.CustomerNotFound(customerId.value))
    }
}
