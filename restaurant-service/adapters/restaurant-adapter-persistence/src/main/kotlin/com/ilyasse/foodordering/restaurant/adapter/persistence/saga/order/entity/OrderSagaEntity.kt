package com.ilyasse.foodordering.restaurant.adapter.persistence.saga.order.entity

import com.ilyasse.foodordering.common.domain.valueobject.OrderApprovalStatus
import com.ilyasse.foodordering.restaurant.adapter.persistence.BaseEntity
import com.ilyasse.foodordering.restaurant.application.outbox.order.RestaurantApprovalResponsePayload
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.Id
import jakarta.persistence.Table
import jakarta.persistence.Version
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.type.SqlTypes
import java.time.Instant
import java.util.UUID

@Table(name = "order_saga")
@Entity
class OrderSagaEntity(
    @Id
    var id: UUID,
    var sagaId: UUID,
    var type: String,
    @Enumerated(EnumType.STRING)
    var approvalStatus: OrderApprovalStatus,
    // jsonb column: Hibernate converts the response to and from JSON.
    @JdbcTypeCode(SqlTypes.JSON)
    var payload: RestaurantApprovalResponsePayload,
    var createdAt: Instant,
    // Optimistic lock: an update made from a stale copy of the row fails instead of overwriting it.
    @Version
    var version: Int,
) : BaseEntity<UUID>() {

    override fun entityId(): UUID = id
}
