package com.ilyasse.foodordering.payment.domain

import com.ilyasse.foodordering.common.domain.ddd.DDDEntity
import com.ilyasse.foodordering.common.domain.valueobject.CustomerId
import com.ilyasse.foodordering.common.domain.valueobject.Money

/** The credit a customer has left to pay with. */
class CreditEntry(
    id: CreditEntryId,
    val customerId: CustomerId,
    totalCreditAmount: Money,
) : DDDEntity<CreditEntryId>(id) {

    var totalCreditAmount: Money = totalCreditAmount
        private set

    fun addCreditAmount(amount: Money) {
        totalCreditAmount += amount
    }

    fun subtractCreditAmount(amount: Money) {
        totalCreditAmount -= amount
    }
}
