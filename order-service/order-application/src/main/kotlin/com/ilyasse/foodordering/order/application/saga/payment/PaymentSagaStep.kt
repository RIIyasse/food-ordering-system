package com.ilyasse.foodordering.order.application.saga.payment

import com.ilyasse.foodordering.common.domain.valueobject.OrderId
import com.ilyasse.foodordering.common.domain.valueobject.PaymentStatus
import com.ilyasse.foodordering.order.application.outbox.restaurantapproval.toRestaurantApprovalRequest
import com.ilyasse.foodordering.order.application.port.output.persistence.OrderRepository
import com.ilyasse.foodordering.order.application.saga.payment.dto.PaymentResponse
import com.ilyasse.foodordering.order.application.saga.restaurantapproval.RestaurantApprovalSagaStore
import com.ilyasse.foodordering.order.application.saga.toSagaStatus
import com.ilyasse.foodordering.order.domain.OrderDomainService
import com.ilyasse.foodordering.order.domain.entity.Order
import com.ilyasse.foodordering.order.domain.exception.OrderNotFoundException
import com.ilyasse.foodordering.saga.SagaStatus
import com.ilyasse.foodordering.saga.SagaStep
import org.slf4j.Logger
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

/**
 * Payment step of the order saga (see docs/saga.md).
 *
 * - [process]: payment completed, PENDING -> PAID. Sends the restaurant approval request.
 * - [compensate]: payment failed (PENDING -> CANCELLED) or refunded (CANCELLING -> CANCELLED). The saga ends there.
 *
 * The [HandlePaymentResponseUseCase] methods are the entry points: they open the transaction, so the order, the saga
 * state and the requests are saved together, and the requests are sent once it is committed (see [PaymentSagaStore]).
 * Each step first looks up the saga's payment step in the status it expects: if there is none, the response was
 * already handled (Kafka delivers at least once) and the step does nothing.
 */
@Component
class PaymentSagaStep(
    private val orderDomainService: OrderDomainService,
    private val orderRepository: OrderRepository,
    private val paymentSagaStore: PaymentSagaStore,
    private val restaurantApprovalSagaStore: RestaurantApprovalSagaStore,
) : SagaStep<PaymentResponse>, HandlePaymentResponseUseCase {

    private val logger: Logger = LoggerFactory.getLogger(javaClass)

    // @Transactional sits on the entry points: process and compensate are called from inside this class,
    // where Spring's transaction proxy is not involved.
    @Transactional
    override fun paymentCompleted(paymentResponse: PaymentResponse) = process(paymentResponse)

    @Transactional
    override fun paymentFailed(paymentResponse: PaymentResponse) = compensate(paymentResponse)

    @Transactional
    override fun paymentRefunded(paymentResponse: PaymentResponse) = compensate(paymentResponse)

    override fun process(data: PaymentResponse) {
        val sagaId = UUID.fromString(data.sagaId)
        val paymentStep = paymentSagaStore.find(sagaId, SagaStatus.STARTED)

        if (paymentStep == null) {
            logAlreadyProcessed(data)
            return
        }

        logger.info("Completing payment for order with id: {}", data.orderId)
        val order = findOrder(data.orderId)
        val orderPaidEvent = orderDomainService.payOrder(order)
        orderRepository.save(order)

        val sagaStatus = order.orderStatus.toSagaStatus() // PAID -> PROCESSING
        paymentSagaStore.move(paymentStep, order, sagaStatus)
        restaurantApprovalSagaStore.start(sagaId, order.orderStatus, sagaStatus, orderPaidEvent.toRestaurantApprovalRequest())
        logger.info("Order with id: {} is paid, restaurant approval requested", data.orderId)
    }

    override fun compensate(data: PaymentResponse) {
        val sagaId = UUID.fromString(data.sagaId)
        val refunded = data.paymentStatus == PaymentStatus.CANCELLED
        // A refund answers the refund request (COMPENSATING). A failure answers either the payment request
        // (STARTED) or a refund request that payment-service could not carry out (COMPENSATING, see scenario 4).
        val expectedStatuses =
            if (refunded) arrayOf(SagaStatus.COMPENSATING) else arrayOf(SagaStatus.STARTED, SagaStatus.COMPENSATING)
        val paymentStep = paymentSagaStore.find(sagaId, *expectedStatuses)
        if (paymentStep == null) {
            logAlreadyProcessed(data)
            return
        }

        logger.info("Cancelling order with id: {}", data.orderId)
        val order = findOrder(data.orderId)
        orderDomainService.cancelOrder(order, data.failureMessages)
        orderRepository.save(order)

        val sagaStatus = if (refunded) SagaStatus.COMPENSATED else SagaStatus.FAILED
        paymentSagaStore.move(paymentStep, order, sagaStatus)
        // After a rejection, the approval step waits in COMPENSATING for the refund: close it too.
        restaurantApprovalSagaStore.find(sagaId, SagaStatus.COMPENSATING)
            ?.let { restaurantApprovalSagaStore.move(it, order, sagaStatus) }
        logger.info("Order with id: {} is cancelled, failure messages: {}", data.orderId, data.failureMessages)
    }

    private fun logAlreadyProcessed(data: PaymentResponse) {
        logger.info(
            "Payment response with saga id: {} and status {} is already processed",
            data.sagaId,
            data.paymentStatus
        )
    }

    private fun findOrder(orderId: String): Order =
        orderRepository.findById(OrderId(UUID.fromString(orderId))) ?: run {
            logger.error("Order with id {} not found", orderId)
            throw OrderNotFoundException("Order with id $orderId not found")
        }
}
