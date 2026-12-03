package com.ilyasse.foodordering.customer.adapter.persistence.customer.adapter

import com.ilyasse.foodordering.common.domain.valueobject.CustomerId
import com.ilyasse.foodordering.customer.adapter.persistence.customer.mapper.CustomerDataAccessMapper
import com.ilyasse.foodordering.customer.adapter.persistence.customer.repository.CustomerJpaRepository
import com.ilyasse.foodordering.customer.application.port.output.persistence.CustomerRepository
import com.ilyasse.foodordering.customer.domain.entity.Customer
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
