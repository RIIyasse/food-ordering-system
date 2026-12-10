package com.ilyasse.foodordering.payment.application.usecase.paymentrequest

import com.ilyasse.foodordering.common.domain.valueobject.CustomerId
import com.ilyasse.foodordering.common.domain.valueobject.Money
import com.ilyasse.foodordering.common.domain.valueobject.OrderId
import com.ilyasse.foodordering.common.domain.valueobject.PaymentOrderStatus
import com.ilyasse.foodordering.common.domain.valueobject.PaymentStatus
import com.ilyasse.foodordering.payment.application.outbox.order.OrderSagaOutbox
import com.ilyasse.foodordering.payment.application.outbox.order.PaymentResponsePayload
import com.ilyasse.foodordering.payment.application.port.output.messaging.order.PaymentResponsePublisher
import com.ilyasse.foodordering.payment.application.port.output.persistence.CreditEntryRepository
import com.ilyasse.foodordering.payment.application.port.output.persistence.CreditHistoryRepository
import com.ilyasse.foodordering.payment.application.port.output.persistence.OrderSagaRepository
import com.ilyasse.foodordering.payment.application.port.output.persistence.PaymentRepository
import com.ilyasse.foodordering.payment.application.saga.OrderSaga
import com.ilyasse.foodordering.payment.application.usecase.paymentrequest.dto.PaymentRequest
import com.ilyasse.foodordering.payment.domain.PaymentDomainServiceImpl
import com.ilyasse.foodordering.payment.domain.entity.CreditEntry
import com.ilyasse.foodordering.payment.domain.entity.CreditHistory
import com.ilyasse.foodordering.payment.domain.entity.Payment
import com.ilyasse.foodordering.payment.domain.exception.PaymentNotFoundException
import com.ilyasse.foodordering.payment.domain.valueobject.CreditEntryId
import com.ilyasse.foodordering.payment.domain.valueobject.TransactionType
import com.ilyasse.foodordering.saga.SagaConstants.ORDER_SAGA_NAME
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatExceptionOfType
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.math.BigDecimal
import java.util.UUID
import kotlin.time.Clock

/**
 * Tests a payment request from the input port to what reaches the output ports. The domain and [OrderSagaOutbox] are
 * the real ones; only the repositories and the publisher are mocks.
 */
class HandlePaymentRequestServiceTest {
    private val paymentRepository: PaymentRepository = mock()
    private val creditEntryRepository: CreditEntryRepository = mock()
    private val creditHistoryRepository: CreditHistoryRepository = mock()
    private val orderSagaRepository: OrderSagaRepository = mock()
    private val publisher: PaymentResponsePublisher = mock()

    private val handlePaymentRequestService = HandlePaymentRequestService(
        paymentDomainService = PaymentDomainServiceImpl(),
        paymentRepository = paymentRepository,
        creditEntryRepository = creditEntryRepository,
        creditHistoryRepository = creditHistoryRepository,
        orderSagaOutbox = OrderSagaOutbox(orderSagaRepository, publisher),
    )

    private val customerId = CustomerId.new()

    @BeforeEach
    fun stubPorts() {
        // 500.00 of credit, matching a history of 700.00 credited and 200.00 debited.
        whenever(creditEntryRepository.findByCustomerId(customerId))
            .thenReturn(CreditEntry(CreditEntryId.new(), customerId, Money("500.00")))
        whenever(creditHistoryRepository.findByCustomerId(customerId)).thenReturn(
            listOf(
                CreditHistory(customerId, Money("700.00"), TransactionType.CREDIT),
                CreditHistory(customerId, Money("200.00"), TransactionType.DEBIT),
            )
        )
        whenever(orderSagaRepository.save(any())).thenAnswer { it.arguments[0] }
    }

    @Test
    fun `saves the payment, the new credit and the response in order_saga, and publishes its message`() {
        val request = paymentRequest(price = "100.00")

        handlePaymentRequestService.completePayment(request)

        val payment = argumentCaptor<Payment>().apply { verify(paymentRepository).save(capture()) }.firstValue
        assertThat(payment.orderId.value).isEqualTo(request.orderId)
        assertThat(payment.paymentStatus).isEqualTo(PaymentStatus.COMPLETED)

        val credit = argumentCaptor<CreditEntry>().apply { verify(creditEntryRepository).save(capture()) }.firstValue
        assertThat(credit.totalCreditAmount).isEqualTo(Money("400.00"))
        val history = argumentCaptor<CreditHistory>().apply { verify(creditHistoryRepository).save(capture()) }.firstValue
        assertThat(history.transactionType).isEqualTo(TransactionType.DEBIT)

        val saga = savedOrderSaga()
        assertThat(saga.sagaId).isEqualTo(request.sagaId)
        assertThat(saga.type).isEqualTo(ORDER_SAGA_NAME)
        assertThat(saga.paymentStatus).isEqualTo(PaymentStatus.COMPLETED)
        assertThat(saga.response.paymentId).isEqualTo(payment.id.value)
        assertThat(saga.response.price).isEqualByComparingTo("100.00")
        verify(publisher).publish(request.sagaId, saga.response)
    }

    @Test
    fun `keeps the customer's credit unchanged when the payment fails`() {
        handlePaymentRequestService.completePayment(paymentRequest(price = "600.00")) // more than the 500.00 left

        verify(paymentRepository).save(any())
        verify(creditEntryRepository, never()).save(any())
        verify(creditHistoryRepository, never()).save(any())
        val saga = savedOrderSaga()
        assertThat(saga.paymentStatus).isEqualTo(PaymentStatus.FAILED)
        assertThat(saga.response.failureMessages).isNotEmpty()
    }

    @Test
    fun `publishes the response again instead of paying twice when the request was already answered`() {
        val request = paymentRequest(price = "100.00")
        val response = response(request)
        whenever(orderSagaRepository.findByTypeAndSagaIdAndPaymentStatus(ORDER_SAGA_NAME, request.sagaId, PaymentStatus.COMPLETED))
            .thenReturn(orderSaga(request, response))

        handlePaymentRequestService.completePayment(request)

        verify(publisher).publish(eq(request.sagaId), eq(response))
        verify(paymentRepository, never()).save(any())
        verify(orderSagaRepository, never()).save(any())
    }

    @Test
    fun `gives the price back when the payment is cancelled`() {
        val request = paymentRequest(price = "100.00", status = PaymentOrderStatus.CANCELLED)
        whenever(paymentRepository.findByOrderId(request.orderId)).thenReturn(
            Payment(OrderId(request.orderId), customerId, Money("100.00"), paymentStatus = PaymentStatus.COMPLETED)
        )

        handlePaymentRequestService.cancelPayment(request)

        val credit = argumentCaptor<CreditEntry>().apply { verify(creditEntryRepository).save(capture()) }.firstValue
        assertThat(credit.totalCreditAmount).isEqualTo(Money("600.00"))
        assertThat(savedOrderSaga().paymentStatus).isEqualTo(PaymentStatus.CANCELLED)
    }

    @Test
    fun `rejects the cancellation of a payment that does not exist`() {
        val request = paymentRequest(price = "100.00", status = PaymentOrderStatus.CANCELLED)

        assertThatExceptionOfType(PaymentNotFoundException::class.java)
            .isThrownBy { handlePaymentRequestService.cancelPayment(request) }
        verify(orderSagaRepository, never()).save(any())
        verify(publisher, never()).publish(any(), any())
    }

    private fun response(request: PaymentRequest) = PaymentResponsePayload(
        paymentId = UUID.randomUUID(),
        customerId = request.customerId,
        orderId = request.orderId,
        price = request.price,
        createdAt = java.time.Instant.now(),
        paymentStatus = PaymentStatus.COMPLETED,
    )

    private fun orderSaga(request: PaymentRequest, response: PaymentResponsePayload) = OrderSaga(
        id = UUID.randomUUID(),
        sagaId = request.sagaId,
        type = ORDER_SAGA_NAME,
        paymentStatus = response.paymentStatus,
        response = response,
        createdAt = Clock.System.now(),
    )

    private fun savedOrderSaga(): OrderSaga =
        argumentCaptor<OrderSaga>().apply { verify(orderSagaRepository).save(capture()) }.firstValue

    private fun paymentRequest(price: String, status: PaymentOrderStatus = PaymentOrderStatus.PENDING) = PaymentRequest(
        id = UUID.randomUUID(),
        sagaId = UUID.randomUUID(),
        orderId = UUID.randomUUID(),
        customerId = customerId.value,
        price = BigDecimal(price),
        createdAt = Clock.System.now(),
        paymentOrderStatus = status,
    )
}
