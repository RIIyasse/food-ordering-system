package com.ilyasse.foodordering.payment.domain.entity

import com.ilyasse.foodordering.common.domain.ddd.AggregateRoot
import com.ilyasse.foodordering.common.domain.valueobject.CustomerId
import com.ilyasse.foodordering.common.domain.valueobject.Money
import com.ilyasse.foodordering.common.domain.valueobject.OrderId
import com.ilyasse.foodordering.common.domain.valueobject.PaymentStatus
import com.ilyasse.foodordering.payment.domain.valueobject.PaymentId
import kotlin.time.Clock
import kotlin.time.Instant

/**
 * The payment of one order. A new payment has no [paymentStatus] until the domain service
 * has checked it against the customer's credit.
 */
class Payment(
    val orderId: OrderId,
    val customerId: CustomerId,
    val price: Money,
    // id and createdAt are generated once, by the constructor defaults.
    override var id: PaymentId = PaymentId.new(),
    val createdAt: Instant = Clock.System.now(),
    paymentStatus: PaymentStatus? = null,
) : AggregateRoot<PaymentId>(id) {

    var paymentStatus: PaymentStatus? = paymentStatus
        private set

    fun validatePayment(failureMessages: MutableList<String>) {
        if (!price.isGreaterThanZero())
            failureMessages += "Total price must be greater than zero!"
    }

    fun updateStatus(paymentStatus: PaymentStatus) {
        this.paymentStatus = paymentStatus
    }
}
