package com.ilyasse.foodordering.payment.adapter.persistence.payment

import com.ilyasse.foodordering.payment.application.port.PaymentRepository
import com.ilyasse.foodordering.payment.domain.Payment
import org.springframework.stereotype.Component
import java.util.UUID

@Component
class PaymentRepositoryImpl(
    private val paymentJpaRepository: PaymentJpaRepository,
    private val paymentDataAccessMapper: PaymentDataAccessMapper,
) : PaymentRepository {

    override fun save(payment: Payment): Payment =
        paymentDataAccessMapper.paymentEntityToPayment(
            paymentJpaRepository.save(paymentDataAccessMapper.paymentToPaymentEntity(payment)),
        )

    override fun findByOrderId(orderId: UUID): Payment? =
        paymentJpaRepository.findByOrderId(orderId)
            ?.let(paymentDataAccessMapper::paymentEntityToPayment)
}
