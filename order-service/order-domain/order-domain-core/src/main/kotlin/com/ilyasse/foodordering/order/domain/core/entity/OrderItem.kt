package com.ilyasse.foodordering.order.domain.core.entity

import com.ilyasse.foodordering.common.domain.ddd.DDDEntity
import com.ilyasse.foodordering.common.domain.valueobject.Money
import com.ilyasse.foodordering.order.domain.core.valueobject.OrderItemID
import com.ilyasse.foodordering.order.domain.core.valueobject.Product

/**
 * A line of an [Order]. It lives inside the Order aggregate and is only reached through its Order,
 * so it does not store the order's id: the persistence adapter sets that foreign key from the parent.
 * Its [id] is local to the order (1..n) and is assigned by [Order.initializeOrder].
 */
class OrderItem(
    val product: Product,
    private val quantity: Int,
    val price: Money,
    val subTotal: Money,
    override var id: OrderItemID = OrderItemID(0L)
) : DDDEntity<OrderItemID>(id) {

    internal fun initializeOrderItem(orderItemID: OrderItemID) {
        this.id = orderItemID
    }

    fun isPriceValid(): Boolean {
        return price.isGreaterThanZero() &&
                price.equals(product.price) &&
                price.multiply(quantity).equals(subTotal);
    }

}
