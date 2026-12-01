package com.ilyasse.foodordering.order.adapter.persistence.customer.adapter

import com.ilyasse.foodordering.common.domain.valueobject.CustomerId
import com.ilyasse.foodordering.order.adapter.persistence.customer.mapper.CustomerDataAccessMapper
import com.ilyasse.foodordering.order.adapter.persistence.customer.repository.CustomerJpaRepository
import com.ilyasse.foodordering.order.application.port.output.persistence.CustomerRepository
import com.ilyasse.foodordering.order.domain.entity.Customer
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Component
import java.util.UUID

@Component
class CustomerRepositoryImpl(
    private val customerJpaRepository: CustomerJpaRepository,
    private val customerDataAccessMapper: CustomerDataAccessMapper,
) : CustomerRepository {

    override fun findCustomer(customerId: UUID): Customer? =
        customerJpaRepository.findByIdOrNull(customerId)
            ?.let(customerDataAccessMapper::customerEntityToCustomer)

    override fun save(customer: Customer) =
        customerJpaRepository.upsert(customer.id.value, customer.username, customer.firstName, customer.lastName)

    override fun delete(customerId: CustomerId) = customerJpaRepository.deleteCustomer(customerId.value)
}
