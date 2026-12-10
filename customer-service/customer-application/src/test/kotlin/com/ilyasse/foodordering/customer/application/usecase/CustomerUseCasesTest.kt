package com.ilyasse.foodordering.customer.application.usecase

import com.ilyasse.foodordering.common.domain.result.Result
import com.ilyasse.foodordering.common.domain.valueobject.CustomerId
import com.ilyasse.foodordering.customer.application.error.CustomerError
import com.ilyasse.foodordering.customer.application.outbox.CustomerEventPayload
import com.ilyasse.foodordering.customer.application.outbox.CustomerEventType
import com.ilyasse.foodordering.customer.application.port.output.messaging.CustomerEventPublisher
import com.ilyasse.foodordering.customer.application.port.output.persistence.CustomerRepository
import com.ilyasse.foodordering.customer.application.usecase.createcustomer.CreateCustomerService
import com.ilyasse.foodordering.customer.application.usecase.createcustomer.dto.CreateCustomerCommand
import com.ilyasse.foodordering.customer.application.usecase.deletecustomer.DeleteCustomerService
import com.ilyasse.foodordering.customer.application.usecase.deletecustomer.dto.DeleteCustomerCommand
import com.ilyasse.foodordering.customer.application.usecase.updatecustomer.UpdateCustomerService
import com.ilyasse.foodordering.customer.application.usecase.updatecustomer.dto.UpdateCustomerCommand
import com.ilyasse.foodordering.customer.domain.entity.Customer
import com.ilyasse.foodordering.customer.domain.exception.CustomerDomainException
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.util.UUID

/**
 * The customer use cases, from the input port to what reaches the output ports. The domain is the real one; the
 * repository and the event publisher are mocks.
 */
class CustomerUseCasesTest {
    private val customerRepository: CustomerRepository = mock()
    private val customerEventPublisher: CustomerEventPublisher = mock()

    private val createCustomerService = CreateCustomerService(customerRepository, customerEventPublisher)
    private val updateCustomerService = UpdateCustomerService(customerRepository, customerEventPublisher)
    private val deleteCustomerService = DeleteCustomerService(customerRepository, customerEventPublisher)

    private val existing = Customer(CustomerId.new(), "user_1", "First", "User")

    @BeforeEach
    fun stubPorts() {
        whenever(customerRepository.save(any())).thenAnswer { it.arguments[0] }
        whenever(customerRepository.findById(existing.id)).thenReturn(existing)
    }

    @Test
    fun `creating a customer saves it and publishes a CREATED event with its values`() {
        val response = (createCustomerService.createCustomer(CreateCustomerCommand("new_user", "New", "User"))
            as Result.Ok).value

        val saved = argumentCaptor<Customer>().apply { verify(customerRepository).save(capture()) }.firstValue
        assertThat(saved.id.value).isEqualTo(response.customerId)
        val event = publishedEvent()
        assertThat(event.eventType).isEqualTo(CustomerEventType.CREATED)
        assertThat(event.customerId).isEqualTo(response.customerId)
        assertThat(event.username).isEqualTo("new_user")
    }

    @Test
    fun `a customer with a blank name is neither saved nor announced`() {
        assertThatThrownBy { createCustomerService.createCustomer(CreateCustomerCommand("new_user", " ", "User")) }
            .isInstanceOf(CustomerDomainException::class.java)

        verify(customerRepository, never()).save(any())
        verify(customerEventPublisher, never()).publish(any())
    }

    @Test
    fun `updating a customer saves the new names and publishes an UPDATED event`() {
        val result = updateCustomerService.updateCustomer(UpdateCustomerCommand(existing.id.value, "renamed", "First", "User"))

        assertThat(result).isEqualTo(Result.Ok(Unit))

        verify(customerRepository).save(existing)
        assertThat(existing.username).isEqualTo("renamed")
        val payload = publishedEvent()
        assertThat(payload.eventType).isEqualTo(CustomerEventType.UPDATED)
        assertThat(payload.username).isEqualTo("renamed")
        // The version saving the change gives the customer.
        assertThat(payload.version).isEqualTo(existing.version + 1)
    }

    @Test
    fun `deleting a customer removes it and announces it with its last values`() {
        val result = deleteCustomerService.deleteCustomer(DeleteCustomerCommand(existing.id.value))

        assertThat(result).isEqualTo(Result.Ok(Unit))

        verify(customerRepository).delete(existing)
        val payload = publishedEvent()
        assertThat(payload.eventType).isEqualTo(CustomerEventType.DELETED)
        assertThat(payload.customerId).isEqualTo(existing.id.value)
        assertThat(payload.username).isEqualTo("user_1")
        // Newer than the stored version: no update sent before the delete can bring the customer back.
        assertThat(payload.version).isEqualTo(existing.version + 1)
    }

    @Test
    fun `updating or deleting an unknown customer returns CustomerNotFound and announces nothing`() {
        val unknownId = UUID.randomUUID()
        val notFound = Result.Err(CustomerError.CustomerNotFound(unknownId))

        assertThat(updateCustomerService.updateCustomer(UpdateCustomerCommand(unknownId, "a", "b", "c"))).isEqualTo(notFound)
        assertThat(deleteCustomerService.deleteCustomer(DeleteCustomerCommand(unknownId))).isEqualTo(notFound)

        verify(customerRepository, never()).delete(any())
        verify(customerEventPublisher, never()).publish(any())
    }

    @Test
    fun `a technical failure is still thrown, for the controller advice`() {
        whenever(customerRepository.save(any())).thenThrow(IllegalStateException("bug"))

        assertThatThrownBy { createCustomerService.createCustomer(CreateCustomerCommand("new_user", "New", "User")) }
            .isInstanceOf(IllegalStateException::class.java)
    }

    private fun publishedEvent(): CustomerEventPayload =
        argumentCaptor<CustomerEventPayload>().apply { verify(customerEventPublisher).publish(capture()) }.firstValue
}
