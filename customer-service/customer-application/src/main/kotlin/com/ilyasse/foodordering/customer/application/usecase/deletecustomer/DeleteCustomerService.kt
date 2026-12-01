package com.ilyasse.foodordering.customer.application.usecase.deletecustomer

import com.ilyasse.foodordering.common.domain.valueobject.CustomerId
import com.ilyasse.foodordering.customer.application.outbox.CustomerOutbox
import com.ilyasse.foodordering.customer.application.port.output.persistence.CustomerRepository
import com.ilyasse.foodordering.customer.application.usecase.deletecustomer.dto.DeleteCustomerCommand
import com.ilyasse.foodordering.customer.domain.exception.CustomerNotFoundException
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

/** Deletes the customer and adds its DELETED outbox row in one transaction. */
@Service
internal class DeleteCustomerService(
    private val customerRepository: CustomerRepository,
    private val customerOutbox: CustomerOutbox,
) : DeleteCustomerUseCase {

    private val logger = LoggerFactory.getLogger(javaClass)

    @Transactional
    override fun deleteCustomer(deleteCustomerCommand: DeleteCustomerCommand) {
        val customerId = CustomerId(deleteCustomerCommand.customerId)
        val customer = customerRepository.findById(customerId)
            ?: throw CustomerNotFoundException("Customer with id ${customerId.value} not found")
        val customerDeletedEvent = customer.delete()
        customerRepository.delete(customerId)
        customerOutbox.addEvent(customerDeletedEvent)
        logger.info("Customer with id {} is deleted", customerId.value)
    }
}
