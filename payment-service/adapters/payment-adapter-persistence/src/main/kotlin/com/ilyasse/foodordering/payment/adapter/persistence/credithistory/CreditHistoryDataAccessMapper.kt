package com.ilyasse.foodordering.payment.adapter.persistence.credithistory

import com.ilyasse.foodordering.common.domain.valueobject.CustomerId
import com.ilyasse.foodordering.common.domain.valueobject.Money

import com.ilyasse.foodordering.payment.domain.CreditHistory
import com.ilyasse.foodordering.payment.domain.CreditHistoryId
import org.springframework.stereotype.Component

@Component
class CreditHistoryDataAccessMapper {

    fun creditHistoryEntityToCreditHistory(creditHistoryEntity: CreditHistoryEntity): CreditHistory = CreditHistory(
        id = CreditHistoryId(creditHistoryEntity.id),
        customerId = CustomerId(creditHistoryEntity.customerId),
        amount = Money(creditHistoryEntity.amount),
        transactionType = creditHistoryEntity.type,
    )

    fun creditHistoryToCreditHistoryEntity(creditHistory: CreditHistory): CreditHistoryEntity = CreditHistoryEntity(
        id = creditHistory.id.value,
        customerId = creditHistory.customerId.value,
        amount = creditHistory.amount.amount,
        type = creditHistory.transactionType,
    )
}
