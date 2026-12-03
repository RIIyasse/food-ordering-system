package com.ilyasse.foodordering.customer.adapter.persistence.outbox.entity

import com.ilyasse.foodordering.customer.adapter.persistence.BaseEntity
import com.ilyasse.foodordering.customer.application.outbox.CustomerEventPayload
import com.ilyasse.foodordering.outbox.OutboxStatus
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

@Table(name = "customer_outbox")
@Entity
class CustomerOutboxEntity(
    @Id
    var id: UUID,
    var createdAt: Instant,
    var processedAt: Instant?,
    // jsonb column: Hibernate converts the payload to and from JSON.
    @JdbcTypeCode(SqlTypes.JSON)
    var payload: CustomerEventPayload,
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
