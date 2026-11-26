package com.ilyasse.foodordering.order.domain.core.entity

import com.ilyasse.foodordering.common.domain.ddd.AggregateRoot
import com.ilyasse.foodordering.common.domain.valueobject.CustomerId
import com.ilyasse.foodordering.common.domain.valueobject.RestaurantId
import com.ilyasse.foodordering.order.domain.core.valueobject.Product

class Restaurant(
    id: RestaurantId,
    val products: MutableList<Product> = mutableListOf(),
    // Defaults to false so a Restaurant built from a request (not loaded from the restaurant's data)
    // is never mistaken for an active one.
    val active: Boolean = false
) : AggregateRoot<RestaurantId>(id) {
}