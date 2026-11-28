package com.ilyasse.foodordering.restaurant.domain.entity

import com.ilyasse.foodordering.common.domain.ddd.DDDEntity
import com.ilyasse.foodordering.common.domain.valueobject.Money
import com.ilyasse.foodordering.restaurant.domain.valueobject.ProductId

/**
 * A product of an order, as the restaurant sees it. An ordered product only carries its id and [quantity]
 * until [updateWithConfirmedNamePriceAndAvailability] copies the restaurant's catalogue values onto it;
 * a product missing from the catalogue stays unavailable and without a price.
 */
class Product(
    id: ProductId,
    val quantity: Int = 0,
    name: String? = null,
    price: Money? = null,
    available: Boolean = false,
) : DDDEntity<ProductId>(id) {

    var name: String? = name
        private set
    var price: Money? = price
        private set
    var available: Boolean = available
        private set

    fun updateWithConfirmedNamePriceAndAvailability(name: String?, price: Money?, available: Boolean) {
        this.name = name
        this.price = price
        this.available = available
    }
}
