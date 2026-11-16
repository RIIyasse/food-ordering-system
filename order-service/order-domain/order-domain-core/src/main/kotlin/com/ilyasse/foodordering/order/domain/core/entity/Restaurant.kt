package com.ilyasse.foodordering.order.domain.core.entity

import com.ilyasse.foodordering.common.domain.ddd.AggregateRoot
import com.ilyasse.foodordering.common.domain.valueobject.CustomerID
import com.ilyasse.foodordering.common.domain.valueobject.RestaurantID
import com.ilyasse.foodordering.order.domain.core.valueobject.Product

class Restaurant(
    id: RestaurantID,
    val products: MutableList<Product>,
    val active: Boolean
) : AggregateRoot<RestaurantID>(id) {
}