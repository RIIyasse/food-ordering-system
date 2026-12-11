package com.ilyasse.foodordering.payment.application.port

import com.ilyasse.foodordering.common.domain.valueobject.CustomerId
import com.ilyasse.foodordering.payment.domain.CreditEntry

interface CreditEntryRepository {
    fun save(creditEntry: CreditEntry): CreditEntry
    /**
     * The customer's credit, locked until the transaction ends: concurrent payments of the same customer wait for
     * each other instead of overwriting each other's credit. Must be called inside a transaction.
     */
    fun findByCustomerId(customerId: CustomerId): CreditEntry?
}
