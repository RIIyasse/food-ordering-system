package com.ilyasse.foodordering.customer.application.usecase.createcustomer

import com.ilyasse.foodordering.common.domain.result.Result
import com.ilyasse.foodordering.common.domain.valueobject.CustomerId
import com.ilyasse.foodordering.customer.application.error.CustomerError
import com.ilyasse.foodordering.customer.application.outbox.toCustomerEventPayload
import com.ilyasse.foodordering.customer.application.port.output.messaging.CustomerEventPublisher
import com.ilyasse.foodordering.customer.application.port.output.persistence.CustomerRepository
import com.ilyasse.foodordering.customer.application.usecase.createcustomer.dto.CreateCustomerCommand
import com.ilyasse.foodordering.customer.application.usecase.createcustomer.dto.CreateCustomerResponse
import com.ilyasse.foodordering.customer.domain.entity.Customer
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.validation.annotation.Validated

/** Saves the customer and its CREATED event in one transaction, so neither exists without the other. */
@Service
@Validated // applies the @Valid constraints declared on CreateCustomerUseCase
internal class CreateCustomerService(
    private val customerRepository: CustomerRepository,
    private val customerEventPublisher: CustomerEventPublisher,
) : CreateCustomerUseCase {

    private val logger = LoggerFactory.getLogger(javaClass)

    @Transactional
    override fun createCustomer(createCustomerCommand: CreateCustomerCommand): Result<CreateCustomerResponse, CustomerError> {
        val customer = Customer(
            id = CustomerId.new(),
            username = createCustomerCommand.username,
            firstName = createCustomerCommand.firstName,
            lastName = createCustomerCommand.lastName,
        )
        val customerCreatedEvent = customer.create()
        customerRepository.save(customer)
        customerEventPublisher.publish(customerCreatedEvent.toCustomerEventPayload())
        logger.info("Customer is created with id {}", customer.id.value)
        return Result.Ok(CreateCustomerResponse(customer.id.value, "Customer created successfully"))
    }
}
