package com.ilyasse.foodordering.payment.application.usecase.paymentrequest

import com.ilyasse.foodordering.common.domain.valueobject.CustomerId
import com.ilyasse.foodordering.common.domain.valueobject.Money
import com.ilyasse.foodordering.common.domain.valueobject.OrderId
import com.ilyasse.foodordering.payment.application.usecase.paymentrequest.dto.PaymentRequest
import com.ilyasse.foodordering.payment.domain.entity.Payment

/** A new payment for the requested order: it generates its own id and creation time. */
internal fun PaymentRequest.toDomain(): Payment = Payment(
    orderId = OrderId(orderId),
    customerId = CustomerId(customerId),
    price = Money(price),
)
