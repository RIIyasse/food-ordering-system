package com.ilyasse.foodordering.order.domain.core.entity

import com.ilyasse.foodordering.common.domain.ddd.AggregateRoot
import com.ilyasse.foodordering.common.domain.valueobject.CustomerID
import com.ilyasse.foodordering.common.domain.valueobject.RestaurantID
import com.ilyasse.foodordering.order.domain.core.valueobject.Product

class Restaurant(
    id: RestaurantID,
    val products: MutableList<Product> = mutableListOf(),
    // Defaults to false so a Restaurant built from a request (not loaded from the restaurant's data)
    // is never mistaken for an active one.
    val active: Boolean = false
) : AggregateRoot<RestaurantID>(id) {
}