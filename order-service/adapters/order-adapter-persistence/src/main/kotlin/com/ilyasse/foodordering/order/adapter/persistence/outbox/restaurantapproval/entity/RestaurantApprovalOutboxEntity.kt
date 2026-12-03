package com.ilyasse.foodordering.order.adapter.persistence.outbox.restaurantapproval.entity

import com.ilyasse.foodordering.common.domain.valueobject.OrderStatus
import com.ilyasse.foodordering.order.adapter.persistence.BaseEntity
import com.ilyasse.foodordering.outbox.OutboxStatus
import com.ilyasse.foodordering.saga.SagaStatus
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.Id
import jakarta.persistence.Table
import jakarta.persistence.Version
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.type.SqlTypes
import java.time.ZonedDateTime
import java.util.UUID

@Table(name = "restaurant_approval_outbox")
@Entity
class RestaurantApprovalOutboxEntity(
    @Id
    var id: UUID,
    var sagaId: UUID,
    var createdAt: ZonedDateTime,
    var processedAt: ZonedDateTime?,
    var type: String,
    // jsonb column: the payload is already JSON (written by the outbox), Hibernate stores the String as is.
    @JdbcTypeCode(SqlTypes.JSON)
    var payload: String,
    @Enumerated(EnumType.STRING)
    var sagaStatus: SagaStatus,
    @Enumerated(EnumType.STRING)
    var orderStatus: OrderStatus,
    @Enumerated(EnumType.STRING)
    var outboxStatus: OutboxStatus,
    // Sends tried so far: the relay stops at outbox-relay.max-attempts.
    var attempts: Int,
    // Optimistic lock: an update made from a stale copy of the row fails instead of overwriting it.
    @Version
    var version: Int,
) : BaseEntity<UUID>() {

    override fun entityId(): UUID = id
}
