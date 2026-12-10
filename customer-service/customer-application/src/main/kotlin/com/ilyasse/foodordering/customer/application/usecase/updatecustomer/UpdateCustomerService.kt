package com.ilyasse.foodordering.customer.application.usecase.updatecustomer

import com.ilyasse.foodordering.common.domain.result.Result
import com.ilyasse.foodordering.common.domain.valueobject.CustomerId
import com.ilyasse.foodordering.customer.application.error.CustomerError
import com.ilyasse.foodordering.customer.application.outbox.toCustomerEventPayload
import com.ilyasse.foodordering.customer.application.port.output.messaging.CustomerEventPublisher
import com.ilyasse.foodordering.customer.application.port.output.persistence.CustomerRepository
import com.ilyasse.foodordering.customer.application.usecase.updatecustomer.dto.UpdateCustomerCommand
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.validation.annotation.Validated

/** Saves the changed customer and its UPDATED event in one transaction. */
@Service
@Validated // applies the @Valid constraints declared on UpdateCustomerUseCase
internal class UpdateCustomerService(
    private val customerRepository: CustomerRepository,
    private val customerEventPublisher: CustomerEventPublisher,
) : UpdateCustomerUseCase {

    private val logger = LoggerFactory.getLogger(javaClass)

    @Transactional
    override fun updateCustomer(updateCustomerCommand: UpdateCustomerCommand): Result<Unit, CustomerError> {
        val customerId = CustomerId(updateCustomerCommand.customerId)
        val customer = customerRepository.findById(customerId) ?: return customerNotFound(customerId)
        val customerUpdatedEvent = with(updateCustomerCommand) { customer.update(username, firstName, lastName) }
        customerRepository.save(customer)
        customerEventPublisher.publish(customerUpdatedEvent.toCustomerEventPayload())
        logger.info("Customer with id {} is updated", customerId.value)
        return Result.Ok(Unit)
    }

    private fun customerNotFound(customerId: CustomerId): Result<Nothing, CustomerError> {
        logger.warn("Customer with id {} not found, nothing to update", customerId.value)
        return Result.Err(CustomerError.CustomerNotFound(customerId.value))
    }
}
