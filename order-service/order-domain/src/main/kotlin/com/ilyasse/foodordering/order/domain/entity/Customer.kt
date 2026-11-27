package com.ilyasse.foodordering.order.domain.entity

import com.ilyasse.foodordering.common.domain.ddd.AggregateRoot
import com.ilyasse.foodordering.common.domain.valueobject.CustomerId

class Customer(id: CustomerId) : AggregateRoot<CustomerId>(id) {
}