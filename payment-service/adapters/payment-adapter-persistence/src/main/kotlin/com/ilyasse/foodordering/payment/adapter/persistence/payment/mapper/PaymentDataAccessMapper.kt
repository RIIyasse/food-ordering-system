package com.ilyasse.foodordering.payment.adapter.persistence.payment.mapper

import com.ilyasse.foodordering.common.domain.valueobject.CustomerId
import com.ilyasse.foodordering.common.domain.valueobject.Money
import com.ilyasse.foodordering.common.domain.valueobject.OrderId
import com.ilyasse.foodordering.payment.adapter.persistence.payment.entity.PaymentEntity
import com.ilyasse.foodordering.payment.domain.entity.Payment
import com.ilyasse.foodordering.payment.domain.valueobject.PaymentId
import org.springframework.stereotype.Component
import kotlin.time.toJavaInstant
import kotlin.time.toKotlinInstant

@Component
class PaymentDataAccessMapper {

    fun paymentToPaymentEntity(payment: Payment): PaymentEntity = PaymentEntity(
        id = payment.id.value,
        customerId = payment.customerId.value,
        orderId = payment.orderId.value,
        price = payment.price.amount,
        // The status column is NOT NULL: a payment is only saved once the domain service has decided it.
        status = checkNotNull(payment.paymentStatus) { "Payment ${payment.id.value} has no status" },
        createdAt = payment.createdAt.toJavaInstant(),
    )

    fun paymentEntityToPayment(paymentEntity: PaymentEntity): Payment = Payment(
        id = PaymentId(paymentEntity.id),
        customerId = CustomerId(paymentEntity.customerId),
        orderId = OrderId(paymentEntity.orderId),
        price = Money(paymentEntity.price),
        createdAt = paymentEntity.createdAt.toKotlinInstant(),
        paymentStatus = paymentEntity.status,
    )
}
