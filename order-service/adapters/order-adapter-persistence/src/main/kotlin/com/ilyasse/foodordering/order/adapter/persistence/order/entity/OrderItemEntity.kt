package com.ilyasse.foodordering.order.adapter.persistence.order.entity

import com.ilyasse.foodordering.order.adapter.persistence.BaseEntity
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.IdClass
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.Table
import java.math.BigDecimal
import java.util.UUID

// Composite primary key (id, order_id): the item id is only unique inside its order (1..n).
@Table(name = "order_items")
@Entity
@IdClass(OrderItemEntityId::class)
class OrderItemEntity(
    @Id
    var id: Long,
    var productId: UUID,
    var price: BigDecimal,
    var quantity: Int,
    var subTotal: BigDecimal,
) : BaseEntity<OrderItemEntityId>() {

    @Id
    @ManyToOne
    @JoinColumn(name = "ORDER_ID")
    var order: OrderEntity? = null

    override fun entityId(): OrderItemEntityId = OrderItemEntityId(id, order?.id)
}
