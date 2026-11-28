package com.ilyasse.foodordering.payment.adapter.persistence.creditentry.mapper

import com.ilyasse.foodordering.common.domain.valueobject.CustomerId
import com.ilyasse.foodordering.common.domain.valueobject.Money
import com.ilyasse.foodordering.payment.adapter.persistence.creditentry.entity.CreditEntryEntity
import com.ilyasse.foodordering.payment.domain.entity.CreditEntry
import com.ilyasse.foodordering.payment.domain.valueobject.CreditEntryId
import org.springframework.stereotype.Component

@Component
class CreditEntryDataAccessMapper {

    fun creditEntryEntityToCreditEntry(creditEntryEntity: CreditEntryEntity): CreditEntry = CreditEntry(
        id = CreditEntryId(creditEntryEntity.id),
        customerId = CustomerId(creditEntryEntity.customerId),
        totalCreditAmount = Money(creditEntryEntity.totalCreditAmount),
    )

    fun creditEntryToCreditEntryEntity(creditEntry: CreditEntry): CreditEntryEntity = CreditEntryEntity(
        id = creditEntry.id.value,
        customerId = creditEntry.customerId.value,
        totalCreditAmount = creditEntry.totalCreditAmount.amount,
    )
}
