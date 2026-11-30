package com.ilyasse.foodordering.payment.application.usecase.paymentrequest

import com.ilyasse.foodordering.common.domain.valueobject.CustomerId
import com.ilyasse.foodordering.common.domain.valueobject.PaymentStatus
import com.ilyasse.foodordering.outbox.OutboxStatus
import com.ilyasse.foodordering.payment.application.exception.PaymentApplicationServiceException
import com.ilyasse.foodordering.payment.application.outbox.order.OrderOutbox
import com.ilyasse.foodordering.payment.application.outbox.order.OrderOutboxRelay
import com.ilyasse.foodordering.payment.application.outbox.order.toPaymentResponse
import com.ilyasse.foodordering.payment.application.port.output.messaging.order.PaymentResponsePublisher
import com.ilyasse.foodordering.payment.application.port.output.persistence.CreditEntryRepository
import com.ilyasse.foodordering.payment.application.port.output.persistence.CreditHistoryRepository
import com.ilyasse.foodordering.payment.application.port.output.persistence.PaymentRepository
import com.ilyasse.foodordering.payment.application.usecase.paymentrequest.dto.PaymentRequest
import com.ilyasse.foodordering.payment.domain.PaymentDomainService
import com.ilyasse.foodordering.payment.domain.entity.CreditEntry
import com.ilyasse.foodordering.payment.domain.entity.CreditHistory
import com.ilyasse.foodordering.payment.domain.entity.Payment
import com.ilyasse.foodordering.payment.domain.event.PaymentEvent
import com.ilyasse.foodordering.payment.domain.exception.PaymentNotFoundException
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

/**
 * Runs a payment request in one transaction: the payment, the customer's credit and the order outbox row that
 * carries the response are saved together. The outbox relay sends the response once it is committed.
 *
 * A request can arrive twice (Kafka delivers at least once). If its response was already sent, it is sent
 * again instead of paying twice; the unique index on the outbox table stops two concurrent copies.
 */
@Service
internal class HandlePaymentRequestService(
    private val paymentDomainService: PaymentDomainService,
    private val paymentRepository: PaymentRepository,
    private val creditEntryRepository: CreditEntryRepository,
    private val creditHistoryRepository: CreditHistoryRepository,
    private val orderOutbox: OrderOutbox,
    private val orderOutboxRelay: OrderOutboxRelay,
    private val paymentResponsePublisher: PaymentResponsePublisher,
) : HandlePaymentRequestUseCase {
    private val logger = LoggerFactory.getLogger(javaClass)

    @Transactional
    override fun completePayment(paymentRequest: PaymentRequest) {
        if (resendIfAlreadyAnswered(paymentRequest, PaymentStatus.COMPLETED)) return

        logger.info("Completing payment for order id: {}", paymentRequest.orderId)
        val payment = paymentRequest.toDomain()
        processPayment(paymentRequest, payment, paymentDomainService::validateAndInitiatePayment)
    }

    @Transactional
    override fun cancelPayment(paymentRequest: PaymentRequest) {
        if (resendIfAlreadyAnswered(paymentRequest, PaymentStatus.CANCELLED)) return

        logger.info("Cancelling payment for order id: {}", paymentRequest.orderId)
        val payment = paymentRepository.findByOrderId(paymentRequest.orderId) ?: run {
            logger.error("Payment with order id: {} could not be found!", paymentRequest.orderId)
            throw PaymentNotFoundException("Payment with order id: ${paymentRequest.orderId} could not be found!")
        }
        processPayment(paymentRequest, payment, paymentDomainService::validateAndCancelPayment)
    }

    private fun processPayment(
        paymentRequest: PaymentRequest,
        payment: Payment,
        domainCall: (Payment, CreditEntry, MutableList<CreditHistory>, MutableList<String>) -> PaymentEvent,
    ) {
        val creditEntry = findCreditEntry(payment.customerId)
        val creditHistories = findCreditHistory(payment.customerId)
        val failureMessages = mutableListOf<String>()
        val paymentEvent = domainCall(payment, creditEntry, creditHistories, failureMessages)
        savePaymentAndCredit(payment, creditEntry, creditHistories, failureMessages)
        orderOutbox.addResponse(
            response = paymentEvent.toPaymentResponse(),
            paymentStatus = checkNotNull(payment.paymentStatus) { "Payment ${payment.id.value} has no status" },
            outboxStatus = OutboxStatus.STARTED,
            sagaId = paymentRequest.sagaId,
        )
    }

    private fun findCreditEntry(customerId: CustomerId): CreditEntry =
        creditEntryRepository.findByCustomerId(customerId) ?: run {
            logger.error("Could not find credit entry for customer: {}", customerId.value)
            throw PaymentApplicationServiceException("Could not find credit entry for customer: ${customerId.value}")
        }

    private fun findCreditHistory(customerId: CustomerId): MutableList<CreditHistory> =
        creditHistoryRepository.findByCustomerId(customerId).toMutableList().ifEmpty {
            logger.error("Could not find credit history for customer: {}", customerId.value)
            throw PaymentApplicationServiceException("Could not find credit history for customer: ${customerId.value}")
        }

    // A failed payment is saved for the record, but the customer's credit is left as it was.
    private fun savePaymentAndCredit(
        payment: Payment,
        creditEntry: CreditEntry,
        creditHistories: List<CreditHistory>,
        failureMessages: List<String>,
    ) {
        paymentRepository.save(payment)
        if (failureMessages.isEmpty()) {
            creditEntryRepository.save(creditEntry)
            creditHistoryRepository.save(creditHistories.last()) // the movement added by the domain service
        }
    }

    /** The response to this request was already sent: send it again (order-service may have missed it). */
    private fun resendIfAlreadyAnswered(paymentRequest: PaymentRequest, paymentStatus: PaymentStatus): Boolean {
        val sentResponse = orderOutbox.findSentBySagaIdAndPaymentStatus(paymentRequest.sagaId, paymentStatus)
            ?: return false
        logger.info("Payment request with saga id: {} is already answered, sending the response again", paymentRequest.sagaId)
        paymentResponsePublisher.publish(sentResponse, orderOutboxRelay::updateOutboxStatus)
        return true
    }
}
