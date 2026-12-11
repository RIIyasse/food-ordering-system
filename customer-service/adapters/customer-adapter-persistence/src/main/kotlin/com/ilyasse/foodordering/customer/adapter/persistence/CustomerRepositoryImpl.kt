package com.ilyasse.foodordering.customer.adapter.persistence

import com.ilyasse.foodordering.common.domain.valueobject.CustomerId

import com.ilyasse.foodordering.customer.application.port.CustomerRepository
import com.ilyasse.foodordering.customer.domain.Customer
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Component

@Component
class CustomerRepositoryImpl(
    private val customerJpaRepository: CustomerJpaRepository,
    private val customerDataAccessMapper: CustomerDataAccessMapper,
) : CustomerRepository {

    override fun save(customer: Customer): Customer =
        customerDataAccessMapper.toCustomer(customerJpaRepository.save(customerDataAccessMapper.toEntity(customer)))

    override fun findById(customerId: CustomerId): Customer? =
        customerJpaRepository.findByIdOrNull(customerId.value)?.let(customerDataAccessMapper::toCustomer)

    override fun delete(customer: Customer) = customerJpaRepository.delete(customerDataAccessMapper.toEntity(customer))
}
