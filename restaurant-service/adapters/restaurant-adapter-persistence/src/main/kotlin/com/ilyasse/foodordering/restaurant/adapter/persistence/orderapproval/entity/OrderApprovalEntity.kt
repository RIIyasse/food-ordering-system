package com.ilyasse.foodordering.restaurant.adapter.persistence.orderapproval.entity

import com.ilyasse.foodordering.common.domain.valueobject.OrderApprovalStatus
import com.ilyasse.foodordering.restaurant.adapter.persistence.BaseEntity
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.util.UUID

@Table(name = "order_approval", schema = "restaurant")
@Entity
class OrderApprovalEntity(
    @Id
    var id: UUID,
    var restaurantId: UUID,
    var orderId: UUID,
    @Enumerated(EnumType.STRING)
    var status: OrderApprovalStatus,
) : BaseEntity<UUID>() {

    override fun entityId(): UUID = id
}
