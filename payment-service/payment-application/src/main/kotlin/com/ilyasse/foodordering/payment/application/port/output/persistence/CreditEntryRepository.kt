package com.ilyasse.foodordering.payment.application.port.output.persistence

import com.ilyasse.foodordering.common.domain.valueobject.CustomerId
import com.ilyasse.foodordering.payment.domain.entity.CreditEntry

interface CreditEntryRepository {
    fun save(creditEntry: CreditEntry): CreditEntry
    fun findByCustomerId(customerId: CustomerId): CreditEntry?
}
