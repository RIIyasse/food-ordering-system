package com.ilyasse.foodordering.customer.domain.entity

import com.ilyasse.foodordering.common.domain.valueobject.CustomerId
import com.ilyasse.foodordering.customer.domain.exception.CustomerDomainException
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test

class CustomerTest {

    @Test
    fun `a new customer with all its names is announced with a created event`() {
        val customer = customer()

        val event = customer.create()

        assertThat(event.aggregateId).isEqualTo(customer.id)
        assertThat(event.customer).isSameAs(customer)
    }

    @Test
    fun `a new customer with blank names is refused`() {
        assertThatThrownBy { customer(username = " ", lastName = "").create() }
            .isInstanceOf(CustomerDomainException::class.java)
            .hasMessageEndingWith("has blank fields: username, lastName")
    }

    @Test
    fun `an update replaces the names and is announced with an updated event`() {
        val customer = customer()

        val event = customer.update("new_name", "New", "Name")

        assertThat(event.customer).isSameAs(customer)
        assertThat(customer.username).isEqualTo("new_name")
        assertThat(customer.firstName).isEqualTo("New")
        assertThat(customer.lastName).isEqualTo("Name")
    }

    @Test
    fun `an update with a blank name is refused and changes nothing`() {
        val customer = customer()

        assertThatThrownBy { customer.update("new_name", "", "Name") }
            .isInstanceOf(CustomerDomainException::class.java)
            .hasMessageEndingWith("has blank fields: firstName")
        assertThat(customer.username).isEqualTo("user")
    }

    private fun customer(username: String = "user", firstName: String = "First", lastName: String = "Last") =
        Customer(CustomerId.new(), username, firstName, lastName)
}
