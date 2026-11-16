package com.ilyasse.foodordering.order.domain.core.entity

import com.ilyasse.foodordering.common.domain.ddd.DDDEntity
import com.ilyasse.foodordering.common.domain.valueobject.Money
import com.ilyasse.foodordering.common.domain.valueobject.OrderID
import com.ilyasse.foodordering.order.domain.core.valueobject.OrderItemID
import com.ilyasse.foodordering.order.domain.core.valueobject.Product

class OrderItem(
    override var id: OrderItemID,
    var orderID: OrderID,
    val product: Product,
    private val quantity: Int,
    val price: Money,
    val subTotal: Money
) : DDDEntity<OrderItemID>(id) {

    fun initializeOrderItem(orderID: OrderID, orderItemID: OrderItemID) {
        this.orderID = orderID;
        this.id = orderItemID
    }

    fun isPriceValid() : Boolean {
        return price.isGreaterThanZero() &&
                price.equals(product.price) &&
                price.multiply(quantity).equals(subTotal);
    }

}
