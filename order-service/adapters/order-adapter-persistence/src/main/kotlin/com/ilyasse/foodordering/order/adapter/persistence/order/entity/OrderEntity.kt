package com.ilyasse.foodordering.order.adapter.persistence.order.entity

import com.ilyasse.foodordering.common.domain.valueobject.OrderPreferences
import com.ilyasse.foodordering.common.domain.valueobject.OrderStatus
import com.ilyasse.foodordering.order.adapter.persistence.BaseEntity
import jakarta.persistence.CascadeType
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.Id
import jakarta.persistence.OneToMany
import jakarta.persistence.OneToOne
import jakarta.persistence.Table
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.type.SqlTypes
import java.math.BigDecimal
import java.util.UUID

@Table(name = "orders")
@Entity
class OrderEntity(
    @Id
    var id: UUID,
    var customerId: UUID,
    var restaurantId: UUID,
    var trackingId: UUID,
    var price: BigDecimal,
    @Enumerated(EnumType.STRING)
    var orderStatus: OrderStatus,
    @JdbcTypeCode(SqlTypes.JSON)
    @Column("order_preferences")
    var orderPreferences: OrderPreferences? = null,
    var failureMessages: String? = null, // the only optional column
) : BaseEntity<UUID>() {

    // Both sides of a bidirectional association are set by the mapper after the OrderEntity is built.
    @OneToOne(mappedBy = "order", cascade = [CascadeType.ALL])
    var address: OrderAddressEntity? = null

    @OneToMany(mappedBy = "order", cascade = [CascadeType.ALL])
    var items: MutableList<OrderItemEntity> = mutableListOf()

    override fun entityId(): UUID = id
}
