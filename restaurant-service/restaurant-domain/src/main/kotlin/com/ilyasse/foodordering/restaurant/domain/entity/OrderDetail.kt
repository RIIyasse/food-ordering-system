package com.ilyasse.foodordering.restaurant.domain.entity

import com.ilyasse.foodordering.common.domain.ddd.DDDEntity
import com.ilyasse.foodordering.common.domain.valueobject.Money
import com.ilyasse.foodordering.common.domain.valueobject.OrderId
import com.ilyasse.foodordering.common.domain.valueobject.OrderStatus

/** The order the restaurant is asked to approve: its status, total and products. */
class OrderDetail(
    id: OrderId,
    val orderStatus: OrderStatus,
    val totalAmount: Money,
    val products: List<Product>,
) : DDDEntity<OrderId>(id)
