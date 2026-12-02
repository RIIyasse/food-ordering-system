package com.ilyasse.foodordering.payment.domain

import com.ilyasse.foodordering.common.domain.valueobject.CustomerId
import com.ilyasse.foodordering.common.domain.valueobject.Money
import com.ilyasse.foodordering.common.domain.valueobject.OrderId
import com.ilyasse.foodordering.common.domain.valueobject.PaymentStatus
import com.ilyasse.foodordering.payment.domain.entity.CreditEntry
import com.ilyasse.foodordering.payment.domain.entity.CreditHistory
import com.ilyasse.foodordering.payment.domain.entity.Payment
import com.ilyasse.foodordering.payment.domain.event.PaymentRefundedEvent
import com.ilyasse.foodordering.payment.domain.event.PaymentCompletedEvent
import com.ilyasse.foodordering.payment.domain.event.PaymentFailedEvent
import com.ilyasse.foodordering.payment.domain.valueobject.CreditEntryId
import com.ilyasse.foodordering.payment.domain.valueobject.TransactionType
import com.ilyasse.foodordering.payment.domain.valueobject.TransactionType.CREDIT
import com.ilyasse.foodordering.payment.domain.valueobject.TransactionType.DEBIT
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

/**
 * The payment rules, tested on plain domain objects: no Spring, no mocks.
 *
 * The customer starts with the same credit as in the seed data (payment-bootstrap db/seed-data/R__seed_data.sql): 500.00 left,
 * from a history of 100.00 + 600.00 credited and 200.00 debited.
 */
class PaymentDomainServiceImplTest {
    private val paymentDomainService = PaymentDomainServiceImpl()

    private val customerId = CustomerId.new()
    private val creditEntry = CreditEntry(CreditEntryId.new(), customerId, Money("500.00"))
    private val creditHistories = mutableListOf(history(CREDIT, "100.00"), history(CREDIT, "600.00"), history(DEBIT, "200.00"))
    private val failureMessages = mutableListOf<String>()

    @Test
    fun `completes the payment and takes the price from the customer's credit`() {
        val payment = payment("100.00")

        val event = paymentDomainService.validateAndInitiatePayment(payment, creditEntry, creditHistories, failureMessages)

        assertThat(event).isInstanceOf(PaymentCompletedEvent::class.java)
        assertThat(event.payment).isSameAs(payment)
        assertThat(event.failureMessages).isEmpty()
        assertThat(payment.paymentStatus).isEqualTo(PaymentStatus.COMPLETED)
        assertThat(creditEntry.totalCreditAmount).isEqualTo(Money("400.00"))
    }

    @Test
    fun `records the payment as a debit in the credit history`() {
        paymentDomainService.validateAndInitiatePayment(payment("100.00"), creditEntry, creditHistories, failureMessages)

        val added = creditHistories.last()
        assertThat(creditHistories).hasSize(4)
        assertThat(added.transactionType).isEqualTo(DEBIT)
        assertThat(added.amount).isEqualTo(Money("100.00"))
        assertThat(added.customerId).isEqualTo(customerId)
    }

    @Test
    fun `fails the payment when the price is more than the customer's credit`() {
        val payment = payment("600.00")

        val event = paymentDomainService.validateAndInitiatePayment(payment, creditEntry, creditHistories, failureMessages)

        assertThat(event).isInstanceOf(PaymentFailedEvent::class.java)
        assertThat(payment.paymentStatus).isEqualTo(PaymentStatus.FAILED)
        assertThat(event.failureMessages)
            .contains("Customer with id=${customerId.value} doesn't have enough credit for payment!")
    }

    @Test
    fun `fails the payment when the credit history does not add up to the credit`() {
        creditHistories.removeLast() // the history now says 700.00, the credit entry 500.00

        val event = paymentDomainService.validateAndInitiatePayment(payment("100.00"), creditEntry, creditHistories, failureMessages)

        assertThat(event).isInstanceOf(PaymentFailedEvent::class.java)
        assertThat(event.failureMessages)
            .containsExactly("Credit history total is not equal to current credit for customer id: ${customerId.value}!")
    }

    @Test
    fun `fails a payment whose price is not more than zero`() {
        val event = paymentDomainService.validateAndInitiatePayment(payment("0.00"), creditEntry, creditHistories, failureMessages)

        assertThat(event).isInstanceOf(PaymentFailedEvent::class.java)
        assertThat(event.failureMessages).contains("Total price must be greater than zero!")
    }

    @Test
    fun `cancels the payment and gives the price back as a credit`() {
        val payment = payment("100.00")

        val event = paymentDomainService.validateAndCancelPayment(payment, creditEntry, creditHistories, failureMessages)

        assertThat(event).isInstanceOf(PaymentRefundedEvent::class.java)
        assertThat(payment.paymentStatus).isEqualTo(PaymentStatus.CANCELLED)
        assertThat(creditEntry.totalCreditAmount).isEqualTo(Money("600.00"))
        assertThat(creditHistories.last().transactionType).isEqualTo(CREDIT)
    }

    private fun payment(price: String) = Payment(OrderId.new(), customerId, Money(price))

    private fun history(type: TransactionType, amount: String) = CreditHistory(customerId, Money(amount), type)
}
