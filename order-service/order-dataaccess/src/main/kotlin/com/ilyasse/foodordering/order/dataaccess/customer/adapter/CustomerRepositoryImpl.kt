package com.ilyasse.foodordering.order.dataaccess.customer.adapter

import com.ilyasse.foodordering.order.application.service.ports.output.repository.CustomerRepository
import com.ilyasse.foodordering.order.dataaccess.customer.mapper.CustomerDataAccessMapper
import com.ilyasse.foodordering.order.dataaccess.customer.repository.CustomerJpaRepository
import com.ilyasse.foodordering.order.domain.core.entity.Customer
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Component
import java.util.UUID

@Component
class CustomerRepositoryImpl(
    private val customerJpaRepository: CustomerJpaRepository,
    private val customerDataAccessMapper: CustomerDataAccessMapper,
) : CustomerRepository {

    override fun findCustomer(customerID: UUID): Customer? =
        customerJpaRepository.findByIdOrNull(customerID)
            ?.let(customerDataAccessMapper::customerEntityToCustomer)
}
