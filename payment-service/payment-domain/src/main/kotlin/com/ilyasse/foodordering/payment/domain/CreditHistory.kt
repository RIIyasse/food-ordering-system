package com.ilyasse.foodordering.payment.domain

import com.ilyasse.foodordering.common.domain.ddd.DDDEntity
import com.ilyasse.foodordering.common.domain.valueobject.CustomerId
import com.ilyasse.foodordering.common.domain.valueobject.Money

/** One movement of a customer's credit. The sum of the history must always match the [CreditEntry]. */
class CreditHistory(
    val customerId: CustomerId,
    val amount: Money,
    val transactionType: TransactionType,
    id: CreditHistoryId = CreditHistoryId.new(),
) : DDDEntity<CreditHistoryId>(id)
