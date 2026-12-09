package com.ilyasse.foodordering.order.application.saga.restaurantapproval

import com.ilyasse.foodordering.common.domain.valueobject.OrderId
import com.ilyasse.foodordering.order.application.outbox.payment.toRefundRequest
import com.ilyasse.foodordering.order.application.port.output.persistence.OrderRepository
import com.ilyasse.foodordering.order.application.saga.payment.PaymentSaga
import com.ilyasse.foodordering.order.application.saga.payment.PaymentSagaStore
import com.ilyasse.foodordering.order.application.saga.restaurantapproval.dto.RestaurantApprovalResponse
import com.ilyasse.foodordering.order.application.saga.toSagaStatus
import com.ilyasse.foodordering.order.domain.OrderDomainService
import com.ilyasse.foodordering.order.domain.entity.Order
import com.ilyasse.foodordering.order.domain.exception.OrderDomainException
import com.ilyasse.foodordering.order.domain.exception.OrderNotFoundException
import com.ilyasse.foodordering.saga.SagaStatus
import com.ilyasse.foodordering.saga.SagaStep
import org.slf4j.Logger
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

/**
 * Restaurant approval step of the order saga (see docs/saga.md).
 *
 * - [process]: the restaurant approved, PAID -> APPROVED. The saga ends there.
 * - [compensate]: the restaurant rejected, PAID -> CANCELLING. Sends the refund request;
 *   [com.ilyasse.foodordering.order.application.saga.payment.PaymentSagaStep.compensate] ends the order once the
 *   refund is done.
 *
 * The [HandleRestaurantApprovalResponseUseCase] methods are the entry points: they open the transaction, so the
 * order, the saga state and the requests are saved together. Each step first looks up the saga's approval step in
 * PROCESSING: if there is none, the response was already handled and the step does nothing.
 */
@Component
class RestaurantApprovalSagaStep(
    private val orderDomainService: OrderDomainService,
    private val orderRepository: OrderRepository,
    private val paymentSagaStore: PaymentSagaStore,
    private val restaurantApprovalSagaStore: RestaurantApprovalSagaStore,
) : SagaStep<RestaurantApprovalResponse>, HandleRestaurantApprovalResponseUseCase {

    private val logger: Logger = LoggerFactory.getLogger(javaClass)

    // @Transactional sits on the entry points: process and compensate are called from inside this class,
    // where Spring's transaction proxy is not involved.
    @Transactional
    override fun orderApproved(restaurantApprovalResponse: RestaurantApprovalResponse) =
        process(restaurantApprovalResponse)

    @Transactional
    override fun orderRejected(restaurantApprovalResponse: RestaurantApprovalResponse) =
        compensate(restaurantApprovalResponse)

    override fun process(data: RestaurantApprovalResponse) {
        val sagaId = UUID.fromString(data.sagaId)
        val approvalStep = restaurantApprovalSagaStore.find(sagaId, SagaStatus.PROCESSING)

        if (approvalStep == null) {
            logAlreadyProcessed(data)
            return
        }

        logger.info("Approving order with id: {}", data.orderId)
        val order = findOrder(data.orderId)
        orderDomainService.approveOrder(order)
        orderRepository.save(order)

        val sagaStatus = order.orderStatus.toSagaStatus() // APPROVED -> SUCCEEDED
        restaurantApprovalSagaStore.move(approvalStep, order, sagaStatus)
        paymentSagaStore.move(findPaymentStep(sagaId), order, sagaStatus)
        logger.info("Order with id: {} is approved", data.orderId)
    }

    override fun compensate(data: RestaurantApprovalResponse) {
        val sagaId = UUID.fromString(data.sagaId)
        val approvalStep = restaurantApprovalSagaStore.find(sagaId, SagaStatus.PROCESSING)

        if (approvalStep == null) {
            logAlreadyProcessed(data)
            return
        }

        logger.info("Cancelling order with id: {}", data.orderId)
        val order = findOrder(data.orderId)
        val orderCancellingEvent = orderDomainService.initiateCancel(order, data.failureMessages)
        orderRepository.save(order)

        val sagaStatus = order.orderStatus.toSagaStatus() // CANCELLING -> COMPENSATING
        restaurantApprovalSagaStore.move(approvalStep, order, sagaStatus)
        paymentSagaStore.moveAndRequest(findPaymentStep(sagaId), order, sagaStatus, orderCancellingEvent.toRefundRequest())
        logger.info("Order with id: {} is cancelling, refund requested, failure messages: {}",
            data.orderId, data.failureMessages.joinToString(","))
    }

    /** After the payment step, the saga's payment step is in PROCESSING. */
    private fun findPaymentStep(sagaId: UUID): PaymentSaga =
        paymentSagaStore.find(sagaId, SagaStatus.PROCESSING)
            ?: throw OrderDomainException("Payment step of saga id $sagaId is not in PROCESSING status")

    private fun logAlreadyProcessed(data: RestaurantApprovalResponse) {
        logger.info("Approval response with saga id: {} and status {} is already processed", data.sagaId, data.orderApprovalStatus)
    }

    private fun findOrder(orderId: String): Order =
        orderRepository.findById(OrderId(UUID.fromString(orderId))) ?: run {
            logger.error("Order with id {} not found", orderId)
            throw OrderNotFoundException("Order with id $orderId not found")
        }
}
