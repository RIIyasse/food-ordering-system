package com.ilyasse.foodordering.payment.application.messaging.paymentrequest

import com.ilyasse.foodordering.common.domain.valueobject.CustomerId
import com.ilyasse.foodordering.common.domain.valueobject.PaymentStatus
import com.ilyasse.foodordering.outbox.OutboxStatus
import com.ilyasse.foodordering.payment.application.exception.PaymentApplicationServiceException
import com.ilyasse.foodordering.payment.application.messaging.paymentrequest.dto.PaymentRequest
import com.ilyasse.foodordering.payment.application.outbox.scheduler.OrderOutboxHelper
import com.ilyasse.foodordering.payment.application.port.output.messaging.PaymentResponseMessagePublisher
import com.ilyasse.foodordering.payment.application.port.output.persistence.CreditEntryRepository
import com.ilyasse.foodordering.payment.application.port.output.persistence.CreditHistoryRepository
import com.ilyasse.foodordering.payment.application.port.output.persistence.PaymentRepository
import com.ilyasse.foodordering.payment.domain.PaymentDomainService
import com.ilyasse.foodordering.payment.domain.entity.CreditEntry
import com.ilyasse.foodordering.payment.domain.entity.CreditHistory
import com.ilyasse.foodordering.payment.domain.entity.Payment
import com.ilyasse.foodordering.payment.domain.event.PaymentEvent
import com.ilyasse.foodordering.payment.domain.exception.PaymentNotFoundException
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional

/**
 * Runs a payment request in one transaction: the payment, the customer's credit and the outbox message
 * that carries the response are saved together. The outbox scheduler publishes the response afterwards.
 *
 * A request can arrive twice (Kafka delivers at least once). If its response was already sent, it is
 * published again instead of paying twice; the unique index on the outbox table stops two concurrent copies.
 */
@Component
internal class PaymentRequestHelper(
    private val paymentDomainService: PaymentDomainService,
    private val paymentRepository: PaymentRepository,
    private val creditEntryRepository: CreditEntryRepository,
    private val creditHistoryRepository: CreditHistoryRepository,
    private val orderOutboxHelper: OrderOutboxHelper,
    private val paymentResponseMessagePublisher: PaymentResponseMessagePublisher,
) {
    private val logger = LoggerFactory.getLogger(javaClass)

    @Transactional
    fun persistPayment(paymentRequest: PaymentRequest) {
        if (publishIfOutboxMessageProcessedForPayment(paymentRequest, PaymentStatus.COMPLETED)) {
            logger.info("An outbox message with saga id: {} is already saved to database!", paymentRequest.sagaId)
            return
        }
        logger.info("Received payment complete event for order id: {}", paymentRequest.orderId)
        val payment = paymentRequest.toDomain()
        processPayment(paymentRequest, payment, paymentDomainService::validateAndInitiatePayment)
    }

    @Transactional
    fun persistCancelPayment(paymentRequest: PaymentRequest) {
        if (publishIfOutboxMessageProcessedForPayment(paymentRequest, PaymentStatus.CANCELLED)) {
            logger.info("An outbox message with saga id: {} is already saved to database!", paymentRequest.sagaId)
            return
        }
        logger.info("Received payment rollback event for order id: {}", paymentRequest.orderId)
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
        val creditEntry = getCreditEntry(payment.customerId)
        val creditHistories = getCreditHistory(payment.customerId)
        val failureMessages = mutableListOf<String>()
        val paymentEvent = domainCall(payment, creditEntry, creditHistories, failureMessages)
        persistDbObjects(payment, creditEntry, creditHistories, failureMessages)
        orderOutboxHelper.saveOrderOutboxMessage(
            orderEventPayload = paymentEvent.toOrderEventPayload(),
            paymentStatus = checkNotNull(payment.paymentStatus) { "Payment ${payment.id.value} has no status" },
            outboxStatus = OutboxStatus.STARTED,
            sagaId = paymentRequest.sagaId,
        )
    }

    private fun getCreditEntry(customerId: CustomerId): CreditEntry =
        creditEntryRepository.findByCustomerId(customerId) ?: run {
            logger.error("Could not find credit entry for customer: {}", customerId.value)
            throw PaymentApplicationServiceException("Could not find credit entry for customer: ${customerId.value}")
        }

    private fun getCreditHistory(customerId: CustomerId): MutableList<CreditHistory> =
        creditHistoryRepository.findByCustomerId(customerId).toMutableList().ifEmpty {
            logger.error("Could not find credit history for customer: {}", customerId.value)
            throw PaymentApplicationServiceException("Could not find credit history for customer: ${customerId.value}")
        }

    // A failed payment is saved for the record, but the customer's credit is left as it was.
    private fun persistDbObjects(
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

    private fun publishIfOutboxMessageProcessedForPayment(
        paymentRequest: PaymentRequest,
        paymentStatus: PaymentStatus,
    ): Boolean {
        val orderOutboxMessage = orderOutboxHelper
            .getCompletedOrderOutboxMessageBySagaIdAndPaymentStatus(paymentRequest.sagaId, paymentStatus)
            ?: return false
        paymentResponseMessagePublisher.publish(orderOutboxMessage, orderOutboxHelper::updateOutboxMessage)
        return true
    }
}
