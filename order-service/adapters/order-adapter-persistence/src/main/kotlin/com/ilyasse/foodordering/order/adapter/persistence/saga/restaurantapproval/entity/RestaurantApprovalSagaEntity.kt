package com.ilyasse.foodordering.order.adapter.persistence.saga.restaurantapproval.entity

import com.ilyasse.foodordering.common.domain.valueobject.OrderStatus
import com.ilyasse.foodordering.order.adapter.persistence.BaseEntity
import com.ilyasse.foodordering.saga.SagaStatus
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.Id
import jakarta.persistence.Table
import jakarta.persistence.Version
import java.time.ZonedDateTime
import java.util.UUID

@Table(name = "restaurant_approval_saga")
@Entity
class RestaurantApprovalSagaEntity(
    @Id
    var id: UUID,
    var sagaId: UUID,
    var type: String,
    @Enumerated(EnumType.STRING)
    var sagaStatus: SagaStatus,
    @Enumerated(EnumType.STRING)
    var orderStatus: OrderStatus,
    var createdAt: ZonedDateTime,
    // Optimistic lock: an update made from a stale copy of the row fails instead of overwriting it.
    @Version
    var version: Int,
) : BaseEntity<UUID>() {

    override fun entityId(): UUID = id
}
