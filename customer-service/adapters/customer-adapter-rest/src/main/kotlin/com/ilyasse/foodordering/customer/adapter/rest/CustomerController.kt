package com.ilyasse.foodordering.customer.adapter.rest

import com.ilyasse.foodordering.application.log.Loggable
import com.ilyasse.foodordering.common.domain.result.fold
import com.ilyasse.foodordering.customer.application.usecase.createcustomer.CreateCustomerUseCase
import com.ilyasse.foodordering.customer.application.usecase.createcustomer.dto.CreateCustomerCommand
import com.ilyasse.foodordering.customer.application.usecase.deletecustomer.DeleteCustomerUseCase
import com.ilyasse.foodordering.customer.application.usecase.deletecustomer.dto.DeleteCustomerCommand
import com.ilyasse.foodordering.customer.application.usecase.updatecustomer.UpdateCustomerUseCase
import com.ilyasse.foodordering.customer.application.usecase.updatecustomer.dto.UpdateCustomerCommand
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

/**
 * The use cases return a Result instead of throwing: each endpoint turns it into its success response, or into the
 * error's status and message (see CustomerErrorResponse.kt).
 */
@RestController
@RequestMapping("/customers")
class CustomerController(
    private val createCustomerUseCase: CreateCustomerUseCase,
    private val updateCustomerUseCase: UpdateCustomerUseCase,
    private val deleteCustomerUseCase: DeleteCustomerUseCase,
) : Loggable {

    @PostMapping
    fun createCustomer(@RequestBody createCustomerCommand: CreateCustomerCommand): ResponseEntity<*> {
        logger.info("Creating customer with username: {}", createCustomerCommand.username)
        return createCustomerUseCase.createCustomer(createCustomerCommand).fold(
            onOk = { ResponseEntity.status(HttpStatus.CREATED).body(it) },
            onErr = { it.toResponseEntity() },
        )
    }

    @PutMapping("/{customerId}")
    fun updateCustomer(@PathVariable customerId: UUID, @RequestBody request: UpdateCustomerRequest): ResponseEntity<*> {
        logger.info("Updating customer with id: {}", customerId)
        return updateCustomerUseCase
            .updateCustomer(UpdateCustomerCommand(customerId, request.username, request.firstName, request.lastName))
            .fold(onOk = { ResponseEntity.noContent().build<Unit>() }, onErr = { it.toResponseEntity() })
    }

    @DeleteMapping("/{customerId}")
    fun deleteCustomer(@PathVariable customerId: UUID): ResponseEntity<*> {
        logger.info("Deleting customer with id: {}", customerId)
        return deleteCustomerUseCase.deleteCustomer(DeleteCustomerCommand(customerId))
            .fold(onOk = { ResponseEntity.noContent().build<Unit>() }, onErr = { it.toResponseEntity() })
    }

    /** Body of the update request: the id comes from the path. */
    data class UpdateCustomerRequest(val username: String, val firstName: String, val lastName: String)
}
