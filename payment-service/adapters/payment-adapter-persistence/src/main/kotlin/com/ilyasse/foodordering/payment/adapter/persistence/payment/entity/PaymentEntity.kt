package com.ilyasse.foodordering.payment.adapter.persistence.payment.entity

import com.ilyasse.foodordering.common.domain.valueobject.PaymentStatus
import com.ilyasse.foodordering.payment.adapter.persistence.BaseEntity
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

@Table(name = "payments")
@Entity
class PaymentEntity(
    @Id
    var id: UUID,
    var customerId: UUID,
    var orderId: UUID,
    var price: BigDecimal,
    @Enumerated(EnumType.STRING)
    var status: PaymentStatus,
    var createdAt: Instant,
) : BaseEntity<UUID>() {

    override fun entityId(): UUID = id
}
