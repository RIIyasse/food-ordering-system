package com.ilyasse.foodordering.payment.application.port.output.persistence

import com.ilyasse.foodordering.common.domain.valueobject.CustomerId
import com.ilyasse.foodordering.payment.domain.entity.CreditHistory

interface CreditHistoryRepository {
    fun save(creditHistory: CreditHistory): CreditHistory
    fun findByCustomerId(customerId: CustomerId): List<CreditHistory>
}
