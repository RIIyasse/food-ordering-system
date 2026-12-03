package com.ilyasse.foodordering.customer.adapter.persistence.customer.mapper

import com.ilyasse.foodordering.common.domain.valueobject.CustomerId
import com.ilyasse.foodordering.customer.adapter.persistence.customer.entity.CustomerEntity
import com.ilyasse.foodordering.customer.domain.entity.Customer
import org.springframework.stereotype.Component

@Component
class CustomerDataAccessMapper {

    fun toEntity(customer: Customer): CustomerEntity = CustomerEntity(
        id = customer.id.value,
        username = customer.username,
        firstName = customer.firstName,
        lastName = customer.lastName,
        version = customer.version,
    )

    fun toCustomer(entity: CustomerEntity): Customer = Customer(
        id = CustomerId(entity.id),
        username = entity.username,
        firstName = entity.firstName,
        lastName = entity.lastName,
        version = entity.version,
    )
}
