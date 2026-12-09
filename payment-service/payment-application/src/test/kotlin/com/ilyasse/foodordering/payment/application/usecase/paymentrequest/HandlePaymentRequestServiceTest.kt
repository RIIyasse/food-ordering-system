package com.ilyasse.foodordering.payment.application.usecase.paymentrequest

import com.ilyasse.foodordering.common.domain.valueobject.CustomerId
import com.ilyasse.foodordering.common.domain.valueobject.Money
import com.ilyasse.foodordering.common.domain.valueobject.OrderId
import com.ilyasse.foodordering.common.domain.valueobject.PaymentOrderStatus
import com.ilyasse.foodordering.common.domain.valueobject.PaymentStatus
import com.ilyasse.foodordering.outbox.OutboxStatus
import com.ilyasse.foodordering.payment.application.outbox.order.OrderOutbox
import com.ilyasse.foodordering.payment.application.outbox.order.OrderOutboxMessage
import com.ilyasse.foodordering.payment.application.outbox.order.OrderSagaOutbox
import com.ilyasse.foodordering.payment.application.outbox.order.PaymentResponseOutbox
import com.ilyasse.foodordering.payment.application.outbox.order.PaymentResponsePayload
import com.ilyasse.foodordering.payment.application.port.output.messaging.order.PaymentResponsePublisher
import com.ilyasse.foodordering.payment.application.port.output.messaging.order.PaymentResponseRecorder
import com.ilyasse.foodordering.payment.application.port.output.persistence.CreditEntryRepository
import com.ilyasse.foodordering.payment.application.port.output.persistence.CreditHistoryRepository
import com.ilyasse.foodordering.payment.application.port.output.persistence.OrderOutboxRepository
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
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever
import java.math.BigDecimal
import java.util.UUID
import kotlin.time.Clock

/**
 * Tests a payment request from the input port to what reaches the output ports. The domain and the
 * order outbox are the real ones; only the repositories, the publisher and the recorder are mocks.
 * The tests at the top level run with the relay (`outbox.publisher: relay`); [WithDebezium] with `cdc`.
 */
class HandlePaymentRequestServiceTest {
    private val paymentRepository: PaymentRepository = mock()
    private val creditEntryRepository: CreditEntryRepository = mock()
    private val creditHistoryRepository: CreditHistoryRepository = mock()
    private val orderOutboxRepository: OrderOutboxRepository = mock()
    private val orderSagaRepository: OrderSagaRepository = mock()
    private val publisher: PaymentResponsePublisher = mock()
    private val recorder: PaymentResponseRecorder = mock()
    private val orderOutbox = OrderOutbox(orderOutboxRepository, orderSagaRepository, publisher)

    private val handlePaymentRequestService = service(orderOutbox)

    private fun service(paymentResponseOutbox: PaymentResponseOutbox) =
        HandlePaymentRequestService(
            paymentDomainService = PaymentDomainServiceImpl(),
            paymentRepository = paymentRepository,
            creditEntryRepository = creditEntryRepository,
            creditHistoryRepository = creditHistoryRepository,
            paymentResponseOutbox = paymentResponseOutbox,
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
        whenever(orderOutboxRepository.save(any())).thenAnswer { it.arguments[0] }
        whenever(orderSagaRepository.save(any())).thenAnswer { it.arguments[0] }
    }

    @Test
    fun `saves the payment, the new credit and a STARTED outbox message with the response`() {
        val request = paymentRequest(price = "100.00")

        handlePaymentRequestService.completePayment(request)

        val payment = argumentCaptor<Payment>().apply { verify(paymentRepository).save(capture()) }.firstValue
        assertThat(payment.orderId.value).isEqualTo(request.orderId)
        assertThat(payment.paymentStatus).isEqualTo(PaymentStatus.COMPLETED)

        val credit = argumentCaptor<CreditEntry>().apply { verify(creditEntryRepository).save(capture()) }.firstValue
        assertThat(credit.totalCreditAmount).isEqualTo(Money("400.00"))
        val history = argumentCaptor<CreditHistory>().apply { verify(creditHistoryRepository).save(capture()) }.firstValue
        assertThat(history.transactionType).isEqualTo(TransactionType.DEBIT)

        val outbox = savedOutboxMessage()
        assertThat(outbox.sagaId).isEqualTo(request.sagaId)
        assertThat(outbox.type).isEqualTo(ORDER_SAGA_NAME)
        assertThat(outbox.outboxStatus).isEqualTo(OutboxStatus.STARTED)
        assertThat(outbox.paymentStatus).isEqualTo(PaymentStatus.COMPLETED)
        assertThat(outbox.payload.paymentId).isEqualTo(payment.id.value)
        assertThat(outbox.payload.price).isEqualByComparingTo("100.00")
    }

    @Test
    fun `keeps the customer's credit unchanged when the payment fails`() {
        handlePaymentRequestService.completePayment(paymentRequest(price = "600.00")) // more than the 500.00 left

        verify(paymentRepository).save(any())
        verify(creditEntryRepository, never()).save(any())
        verify(creditHistoryRepository, never()).save(any())
        val outbox = savedOutboxMessage()
        assertThat(outbox.paymentStatus).isEqualTo(PaymentStatus.FAILED)
        assertThat(outbox.payload.failureMessages).isNotEmpty()
    }

    @Test
    fun `publishes the response again instead of paying twice when the request was already answered`() {
        val request = paymentRequest(price = "100.00")
        val response = response(request)
        whenever(
            orderOutboxRepository.findByTypeAndSagaIdAndPaymentStatusAndOutboxStatus(
                ORDER_SAGA_NAME, request.sagaId, PaymentStatus.COMPLETED, OutboxStatus.COMPLETED,
            )
        ).thenReturn(outboxMessage(request, response))

        handlePaymentRequestService.completePayment(request)

        assertResentWithoutPaying(request, response)
    }

    // While the flag changes, an instance with the relay can get a copy of a request an instance with Debezium answered.
    @Test
    fun `publishes the response again when an instance with Debezium answered the request`() {
        val request = paymentRequest(price = "100.00")
        val response = response(request)
        whenever(orderSagaRepository.findByTypeAndSagaIdAndPaymentStatus(ORDER_SAGA_NAME, request.sagaId, PaymentStatus.COMPLETED))
            .thenReturn(orderSaga(request, response))

        handlePaymentRequestService.completePayment(request)

        assertResentWithoutPaying(request, response)
    }

    private fun assertResentWithoutPaying(request: PaymentRequest, response: PaymentResponsePayload) {
        val resent = argumentCaptor<OrderOutboxMessage>().apply { verify(publisher).publish(capture()) }.firstValue
        assertThat(resent.sagaId).isEqualTo(request.sagaId)
        assertThat(resent.payload).isEqualTo(response)
        verify(paymentRepository, never()).save(any())
        verify(orderOutboxRepository, never()).save(any())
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
        assertThat(savedOutboxMessage().paymentStatus).isEqualTo(PaymentStatus.CANCELLED)
    }

    @Test
    fun `rejects the cancellation of a payment that does not exist`() {
        val request = paymentRequest(price = "100.00", status = PaymentOrderStatus.CANCELLED)

        assertThatExceptionOfType(PaymentNotFoundException::class.java)
            .isThrownBy { handlePaymentRequestService.cancelPayment(request) }
        verify(orderOutboxRepository, never()).save(any())
    }

    /** `outbox.publisher: cdc`: the response goes to order_saga, and its message to `outbox_event`. */
    @Nested
    inner class WithDebezium {
        private val handlePaymentRequestService = service(OrderSagaOutbox(orderSagaRepository, orderOutbox, recorder))

        @Test
        fun `saves the response in order_saga and records its message, and writes nothing to order_outbox`() {
            val request = paymentRequest(price = "100.00")

            handlePaymentRequestService.completePayment(request)

            val saga = argumentCaptor<OrderSaga>().apply { verify(orderSagaRepository).save(capture()) }.firstValue
            assertThat(saga.sagaId).isEqualTo(request.sagaId)
            assertThat(saga.type).isEqualTo(ORDER_SAGA_NAME)
            assertThat(saga.paymentStatus).isEqualTo(PaymentStatus.COMPLETED)
            assertThat(saga.response.price).isEqualByComparingTo("100.00")
            verify(recorder).record(request.sagaId, saga.response)
            verify(orderOutboxRepository, never()).save(any())
            verifyNoInteractions(publisher)
        }

        @Test
        fun `records the response again instead of paying twice when order_saga has it`() {
            val request = paymentRequest(price = "100.00")
            val response = response(request)
            whenever(orderSagaRepository.findByTypeAndSagaIdAndPaymentStatus(ORDER_SAGA_NAME, request.sagaId, PaymentStatus.COMPLETED))
                .thenReturn(orderSaga(request, response))

            handlePaymentRequestService.completePayment(request)

            assertRecordedAgainWithoutPaying(request, response)
        }

        // The previous release, or an instance with the relay, wrote it: the relay may not have sent it yet.
        @Test
        fun `records the response again instead of paying twice when order_outbox has it, even not sent yet`() {
            val request = paymentRequest(price = "100.00")
            val response = response(request)
            whenever(orderOutboxRepository.findFirstByTypeAndSagaIdAndPaymentStatus(ORDER_SAGA_NAME, request.sagaId, PaymentStatus.COMPLETED))
                .thenReturn(outboxMessage(request, response).copy(outboxStatus = OutboxStatus.STARTED))

            handlePaymentRequestService.completePayment(request)

            assertRecordedAgainWithoutPaying(request, response)
        }

        private fun assertRecordedAgainWithoutPaying(request: PaymentRequest, response: PaymentResponsePayload) {
            verify(recorder).record(eq(request.sagaId), eq(response))
            verify(paymentRepository, never()).save(any())
            verify(orderSagaRepository, never()).save(any())
            verifyNoInteractions(publisher)
        }
    }

    private fun response(request: PaymentRequest) = PaymentResponsePayload(
        paymentId = UUID.randomUUID(),
        customerId = request.customerId,
        orderId = request.orderId,
        price = request.price,
        createdAt = java.time.Instant.now(),
        paymentStatus = PaymentStatus.COMPLETED,
    )

    private fun outboxMessage(request: PaymentRequest, response: PaymentResponsePayload) = OrderOutboxMessage(
        id = UUID.randomUUID(),
        sagaId = request.sagaId,
        createdAt = Clock.System.now(),
        processedAt = null,
        type = ORDER_SAGA_NAME,
        payload = response,
        paymentStatus = response.paymentStatus,
        outboxStatus = OutboxStatus.COMPLETED,
    )

    private fun orderSaga(request: PaymentRequest, response: PaymentResponsePayload) = OrderSaga(
        id = UUID.randomUUID(),
        sagaId = request.sagaId,
        type = ORDER_SAGA_NAME,
        paymentStatus = response.paymentStatus,
        response = response,
        createdAt = Clock.System.now(),
    )

    private fun savedOutboxMessage(): OrderOutboxMessage =
        argumentCaptor<OrderOutboxMessage>().apply { verify(orderOutboxRepository).save(capture()) }.firstValue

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
