package com.ilyasse.foodordering.payment.application.port

import com.ilyasse.foodordering.payment.domain.Payment
import java.util.UUID

interface PaymentRepository {
    fun save(payment: Payment): Payment
    fun findByOrderId(orderId: UUID): Payment?
}
