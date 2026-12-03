package com.ilyasse.foodordering.payment.adapter.persistence.outbox.order.entity

import com.ilyasse.foodordering.common.domain.valueobject.PaymentStatus
import com.ilyasse.foodordering.outbox.OutboxStatus
import com.ilyasse.foodordering.payment.adapter.persistence.BaseEntity
import com.ilyasse.foodordering.payment.application.outbox.order.PaymentResponsePayload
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

@Table(name = "order_outbox")
@Entity
class OrderOutboxEntity(
    @Id
    var id: UUID,
    var sagaId: UUID,
    var createdAt: Instant,
    var processedAt: Instant?,
    var type: String,
    // jsonb column: Hibernate converts the payload to and from JSON.
    @JdbcTypeCode(SqlTypes.JSON)
    var payload: PaymentResponsePayload,
    @Enumerated(EnumType.STRING)
    var outboxStatus: OutboxStatus,
    // Sends tried so far: the relay stops at outbox-relay.max-attempts.
    var attempts: Int,
    @Enumerated(EnumType.STRING)
    var paymentStatus: PaymentStatus,
    // Optimistic lock: an update made from a stale copy of the row fails instead of overwriting it.
    @Version
    var version: Int,
) : BaseEntity<UUID>() {

    override fun entityId(): UUID = id
}
