package com.ilyasse.foodordering.order.domain.entity

import com.ilyasse.foodordering.common.domain.ddd.AggregateRoot
import com.ilyasse.foodordering.common.domain.valueobject.CustomerId

/**
 * order-service's copy of a customer of customer-service, kept up to date from the customer topic
 * (see docs/adr/0001-sync-customer-data.md). An order can only be placed by a customer found here.
 */
class Customer(
    id: CustomerId,
    val username: String,
    val firstName: String,
    val lastName: String,
) : AggregateRoot<CustomerId>(id)
