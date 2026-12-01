package com.ilyasse.foodordering.customer.adapter.rest

import com.ilyasse.foodordering.application.log.Loggable
import com.ilyasse.foodordering.customer.application.usecase.createcustomer.CreateCustomerUseCase
import com.ilyasse.foodordering.customer.application.usecase.createcustomer.dto.CreateCustomerCommand
import com.ilyasse.foodordering.customer.application.usecase.createcustomer.dto.CreateCustomerResponse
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

@RestController
@RequestMapping("/customers")
class CustomerController(
    private val createCustomerUseCase: CreateCustomerUseCase,
    private val updateCustomerUseCase: UpdateCustomerUseCase,
    private val deleteCustomerUseCase: DeleteCustomerUseCase,
) : Loggable {

    @PostMapping
    fun createCustomer(@RequestBody createCustomerCommand: CreateCustomerCommand): ResponseEntity<CreateCustomerResponse> {
        logger.info("Creating customer with username: {}", createCustomerCommand.username)
        val createCustomerResponse = createCustomerUseCase.createCustomer(createCustomerCommand)
        return ResponseEntity.status(HttpStatus.CREATED).body(createCustomerResponse)
    }

    @PutMapping("/{customerId}")
    fun updateCustomer(@PathVariable customerId: UUID, @RequestBody request: UpdateCustomerRequest): ResponseEntity<Unit> {
        logger.info("Updating customer with id: {}", customerId)
        updateCustomerUseCase.updateCustomer(
            UpdateCustomerCommand(customerId, request.username, request.firstName, request.lastName)
        )
        return ResponseEntity.noContent().build()
    }

    @DeleteMapping("/{customerId}")
    fun deleteCustomer(@PathVariable customerId: UUID): ResponseEntity<Unit> {
        logger.info("Deleting customer with id: {}", customerId)
        deleteCustomerUseCase.deleteCustomer(DeleteCustomerCommand(customerId))
        return ResponseEntity.noContent().build()
    }

    /** Body of the update request: the id comes from the path. */
    data class UpdateCustomerRequest(val username: String, val firstName: String, val lastName: String)
}
