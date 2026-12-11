package com.ilyasse.foodordering.payment.adapter.persistence.creditentry

import com.ilyasse.foodordering.common.persistence.BaseEntity
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.math.BigDecimal
import java.util.UUID

@Table(name = "credit_entry")
@Entity
class CreditEntryEntity(
    @Id
    var id: UUID,
    var customerId: UUID,
    var totalCreditAmount: BigDecimal,
) : BaseEntity<UUID>() {

    override fun entityId(): UUID = id
}
