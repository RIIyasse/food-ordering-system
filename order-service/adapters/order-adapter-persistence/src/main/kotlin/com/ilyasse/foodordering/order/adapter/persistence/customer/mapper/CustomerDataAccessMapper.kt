package com.ilyasse.foodordering.order.adapter.persistence.customer.mapper

import com.ilyasse.foodordering.common.domain.valueobject.CustomerId
import com.ilyasse.foodordering.order.adapter.persistence.customer.entity.CustomerEntity
import com.ilyasse.foodordering.order.domain.entity.Customer
import org.springframework.stereotype.Component

@Component
class CustomerDataAccessMapper {

    fun customerEntityToCustomer(customerEntity: CustomerEntity): Customer =
        Customer(
            id = CustomerId(customerEntity.id),
            username = customerEntity.username,
            firstName = customerEntity.firstName,
            lastName = customerEntity.lastName,
        )
}
