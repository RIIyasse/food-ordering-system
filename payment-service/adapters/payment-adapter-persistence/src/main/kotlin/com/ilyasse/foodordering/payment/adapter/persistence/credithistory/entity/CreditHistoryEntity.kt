package com.ilyasse.foodordering.payment.adapter.persistence.credithistory.entity

import com.ilyasse.foodordering.payment.adapter.persistence.BaseEntity
import com.ilyasse.foodordering.payment.domain.valueobject.TransactionType
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.math.BigDecimal
import java.util.UUID

@Table(name = "credit_history")
@Entity
class CreditHistoryEntity(
    @Id
    var id: UUID,
    var customerId: UUID,
    var amount: BigDecimal,
    @Enumerated(EnumType.STRING)
    var type: TransactionType,
) : BaseEntity<UUID>() {

    override fun entityId(): UUID = id
}
