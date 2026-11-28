package com.ilyasse.foodordering.payment.application.port.output.persistence

import com.ilyasse.foodordering.payment.domain.entity.Payment
import java.util.UUID

interface PaymentRepository {
    fun save(payment: Payment): Payment
    fun findByOrderId(orderId: UUID): Payment?
}
