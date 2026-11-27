package com.ilyasse.foodordering.order.adapter.persistence.customer.adapter

import com.ilyasse.foodordering.order.application.port.output.persistence.CustomerRepository
import com.ilyasse.foodordering.order.adapter.persistence.customer.mapper.CustomerDataAccessMapper
import com.ilyasse.foodordering.order.adapter.persistence.customer.repository.CustomerJpaRepository
import com.ilyasse.foodordering.order.domain.entity.Customer
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Component
import java.util.UUID

@Component
class CustomerRepositoryImpl(
    private val customerJpaRepository: CustomerJpaRepository,
    private val customerDataAccessMapper: CustomerDataAccessMapper,
) : CustomerRepository {

    override fun findCustomer(customerId: UUID): com.ilyasse.foodordering.order.domain.entity.Customer? =
        customerJpaRepository.findByIdOrNull(customerId)
            ?.let(customerDataAccessMapper::customerEntityToCustomer)
}
