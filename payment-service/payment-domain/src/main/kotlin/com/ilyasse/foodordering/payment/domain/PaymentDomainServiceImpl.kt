package com.ilyasse.foodordering.payment.domain

import com.ilyasse.foodordering.common.domain.valueobject.Money
import com.ilyasse.foodordering.common.domain.valueobject.PaymentStatus
import com.ilyasse.foodordering.common.domain.valueobject.sum
import com.ilyasse.foodordering.payment.domain.entity.CreditEntry
import com.ilyasse.foodordering.payment.domain.entity.CreditHistory
import com.ilyasse.foodordering.payment.domain.entity.Payment
import com.ilyasse.foodordering.payment.domain.event.PaymentCancelledEvent
import com.ilyasse.foodordering.payment.domain.event.PaymentCompletedEvent
import com.ilyasse.foodordering.payment.domain.event.PaymentEvent
import com.ilyasse.foodordering.payment.domain.event.PaymentFailedEvent
import com.ilyasse.foodordering.payment.domain.valueobject.TransactionType
import org.slf4j.LoggerFactory

class PaymentDomainServiceImpl : PaymentDomainService {

    private val log = LoggerFactory.getLogger(javaClass)

    override fun validateAndInitiatePayment(
        payment: Payment,
        creditEntry: CreditEntry,
        creditHistories: MutableList<CreditHistory>,
        failureMessages: MutableList<String>,
    ): PaymentEvent {
        payment.validatePayment(failureMessages)
        validateCreditEntry(payment, creditEntry, failureMessages)
        creditEntry.subtractCreditAmount(payment.price)
        updateCreditHistory(payment, creditHistories, TransactionType.DEBIT)
        validateCreditHistory(creditEntry, creditHistories, failureMessages)

        if (failureMessages.isEmpty()) {
            log.info("Payment is initiated for order id: {}", payment.orderId.value)
            payment.updateStatus(PaymentStatus.COMPLETED)
            return PaymentCompletedEvent(payment.id, payment)
        }
        log.info("Payment initiation is failed for order id: {}", payment.orderId.value)
        payment.updateStatus(PaymentStatus.FAILED)
        return PaymentFailedEvent(payment.id, payment, failureMessages.toList())
    }

    override fun validateAndCancelPayment(
        payment: Payment,
        creditEntry: CreditEntry,
        creditHistories: MutableList<CreditHistory>,
        failureMessages: MutableList<String>,
    ): PaymentEvent {
        payment.validatePayment(failureMessages)
        creditEntry.addCreditAmount(payment.price)
        updateCreditHistory(payment, creditHistories, TransactionType.CREDIT)

        if (failureMessages.isEmpty()) {
            log.info("Payment is cancelled for order id: {}", payment.orderId.value)
            payment.updateStatus(PaymentStatus.CANCELLED)
            return PaymentCancelledEvent(payment.id, payment)
        }
        log.info("Payment cancellation is failed for order id: {}", payment.orderId.value)
        payment.updateStatus(PaymentStatus.FAILED)
        return PaymentFailedEvent(payment.id, payment, failureMessages.toList())
    }

    private fun validateCreditEntry(payment: Payment, creditEntry: CreditEntry, failureMessages: MutableList<String>) {
        if (payment.price.isGreaterThan(creditEntry.totalCreditAmount)) {
            log.error("Customer with id: {} doesn't have enough credit for payment!", payment.customerId.value)
            failureMessages += "Customer with id=${payment.customerId.value} doesn't have enough credit for payment!"
        }
    }

    private fun updateCreditHistory(
        payment: Payment,
        creditHistories: MutableList<CreditHistory>,
        transactionType: TransactionType,
    ) {
        creditHistories += CreditHistory(
            customerId = payment.customerId,
            amount = payment.price,
            transactionType = transactionType,
        )
    }

    private fun validateCreditHistory(
        creditEntry: CreditEntry,
        creditHistories: List<CreditHistory>,
        failureMessages: MutableList<String>,
    ) {
        val totalCreditHistory = totalHistoryAmount(creditHistories, TransactionType.CREDIT)
        val totalDebitHistory = totalHistoryAmount(creditHistories, TransactionType.DEBIT)
        val customerId = creditEntry.customerId.value

        if (totalDebitHistory.isGreaterThan(totalCreditHistory)) {
            log.error("Customer with id: {} doesn't have enough credit according to credit history", customerId)
            failureMessages += "Customer with id=$customerId doesn't have enough credit according to credit history!"
        }
        if (creditEntry.totalCreditAmount != totalCreditHistory - totalDebitHistory) {
            log.error("Credit history total is not equal to current credit for customer id: {}!", customerId)
            failureMessages += "Credit history total is not equal to current credit for customer id: $customerId!"
        }
    }

    private fun totalHistoryAmount(creditHistories: List<CreditHistory>, transactionType: TransactionType): Money =
        creditHistories.filter { it.transactionType == transactionType }.map { it.amount }.sum()
}
