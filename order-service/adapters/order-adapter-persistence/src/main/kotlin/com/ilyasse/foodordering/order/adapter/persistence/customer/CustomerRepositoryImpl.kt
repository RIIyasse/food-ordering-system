package com.ilyasse.foodordering.order.adapter.persistence.customer

import com.ilyasse.foodordering.order.application.port.CustomerRepository
import com.ilyasse.foodordering.order.domain.Customer
import org.springframework.stereotype.Component
import java.util.UUID

@Component
class CustomerRepositoryImpl(
    private val customerJpaRepository: CustomerJpaRepository,
    private val customerDataAccessMapper: CustomerDataAccessMapper,
) : CustomerRepository {

    override fun findCustomer(customerId: UUID): Customer? =
        customerJpaRepository.findByIdAndDeletedFalse(customerId)
            ?.let(customerDataAccessMapper::customerEntityToCustomer)

    override fun saveIfNewer(customer: Customer, version: Long): Boolean =
        customerJpaRepository.upsertIfNewer(
            customer.id.value, customer.username, customer.firstName, customer.lastName, version, deleted = false,
        ) == 1

    override fun deleteIfNewer(customer: Customer, version: Long): Boolean =
        customerJpaRepository.upsertIfNewer(
            customer.id.value, customer.username, customer.firstName, customer.lastName, version, deleted = true,
        ) == 1
}
