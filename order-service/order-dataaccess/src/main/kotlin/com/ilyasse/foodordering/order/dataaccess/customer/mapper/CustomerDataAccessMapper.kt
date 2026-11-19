package com.ilyasse.foodordering.order.dataaccess.customer.mapper

import com.ilyasse.foodordering.common.domain.valueobject.CustomerID
import com.ilyasse.foodordering.order.dataaccess.customer.entity.CustomerEntity
import com.ilyasse.foodordering.order.domain.core.entity.Customer
import org.springframework.stereotype.Component

@Component
class CustomerDataAccessMapper {

    fun customerEntityToCustomer(customerEntity: CustomerEntity): Customer =
        Customer(CustomerID(customerEntity.id))
}
