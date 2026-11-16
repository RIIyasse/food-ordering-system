package com.ilyasse.foodordering.order.domain.core.entity

import com.ilyasse.foodordering.common.domain.ddd.AggregateRoot
import com.ilyasse.foodordering.common.domain.valueobject.CustomerID

class Customer(id: CustomerID) : AggregateRoot<CustomerID>(id) {
}