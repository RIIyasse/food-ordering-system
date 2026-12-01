package com.ilyasse.foodordering.customer.adapter.rest

import com.ilyasse.foodordering.customer.application.error.CustomerError
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.springframework.http.HttpStatus
import java.util.UUID

class CustomerErrorResponseTest {

    @Test
    fun `a customer not found is a 404 that names the customer`() {
        val customerId = UUID.randomUUID()

        val response = CustomerError.CustomerNotFound(customerId).toResponseEntity()

        assertThat(response.statusCode).isEqualTo(HttpStatus.NOT_FOUND)
        assertThat(response.body!!.reason).isEqualTo("Not Found")
        assertThat(response.body!!.message).isEqualTo("Customer with id $customerId not found")
    }
}
