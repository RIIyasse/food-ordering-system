package com.ilyasse.foodordering.order.adapter.persistence.order.entity

import com.ilyasse.foodordering.order.adapter.persistence.BaseEntity
import jakarta.persistence.Entity
import jakarta.persistence.FetchType
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.OneToOne
import jakarta.persistence.Table
import java.util.UUID

@Entity
@Table(name = "order_address")
class OrderAddressEntity(
    @Id
    var id: UUID,
    var street: String,
    var postalCode: String,
    var city: String,
) : BaseEntity<UUID>() {

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "ORDER_ID")
    var order: OrderEntity? = null

    override fun entityId(): UUID = id
}
