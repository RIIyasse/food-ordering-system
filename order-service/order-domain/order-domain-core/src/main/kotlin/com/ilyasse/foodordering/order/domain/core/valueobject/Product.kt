package com.ilyasse.foodordering.order.domain.core.valueobject

import com.ilyasse.foodordering.common.domain.ddd.DDDEntity
import com.ilyasse.foodordering.common.domain.valueobject.Money

class Product(
    id: ProductId,
    var name: String? = null,
    var price: Money? = null
) : DDDEntity<ProductId>(id) {
    fun updateWithConfirmedNameAndPrice(name: String, price: Money) {
        this.name = name;
        this.price = price;
    }
}