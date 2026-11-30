package com.ilyasse.foodordering.order.application.saga.restaurantapproval

import com.ilyasse.foodordering.common.domain.valueobject.OrderId
import com.ilyasse.foodordering.order.application.outbox.payment.PaymentOutbox
import com.ilyasse.foodordering.order.application.outbox.payment.PaymentOutboxMessage
import com.ilyasse.foodordering.order.application.outbox.payment.toRefundRequest
import com.ilyasse.foodordering.order.application.outbox.payment.updatedWith
import com.ilyasse.foodordering.order.application.outbox.restaurantapproval.RestaurantApprovalOutbox
import com.ilyasse.foodordering.order.application.outbox.restaurantapproval.updatedWith
import com.ilyasse.foodordering.order.application.port.output.persistence.OrderRepository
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
 * - [compensate]: the restaurant rejected, PAID -> CANCELLING. Turns the saga's payment outbox row into the refund
 *   request; [com.ilyasse.foodordering.order.application.saga.payment.PaymentSagaStep.compensate] ends the order
 *   once the refund is done.
 *
 * The [HandleRestaurantApprovalResponseUseCase] methods are the entry points: they open the transaction, so the
 * order and the outbox rows are saved together. Each step first looks up the saga's approval outbox row in
 * PROCESSING: if there is none, the response was already handled and the step does nothing.
 */
@Component
class RestaurantApprovalSagaStep(
    private val orderDomainService: OrderDomainService,
    private val orderRepository: OrderRepository,
    private val paymentOutbox: PaymentOutbox,
    private val restaurantApprovalOutbox: RestaurantApprovalOutbox,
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
        val approvalOutboxMessage = restaurantApprovalOutbox.findBySagaIdAndSagaStatus(sagaId, SagaStatus.PROCESSING)

        if (approvalOutboxMessage == null) {
            logAlreadyProcessed(data)
            return
        }

        logger.info("Approving order with id: {}", data.orderId)
        val order = findOrder(data.orderId)
        orderDomainService.approveOrder(order)
        orderRepository.save(order)

        val sagaStatus = order.orderStatus.toSagaStatus() // APPROVED -> SUCCEEDED
        restaurantApprovalOutbox.save(approvalOutboxMessage.updatedWith(order, sagaStatus))
        paymentOutbox.save(findPaymentOutboxMessage(sagaId).updatedWith(order, sagaStatus))
        logger.info("Order with id: {} is approved", data.orderId)
    }

    override fun compensate(data: RestaurantApprovalResponse) {
        val sagaId = UUID.fromString(data.sagaId)
        val approvalOutboxMessage = restaurantApprovalOutbox.findBySagaIdAndSagaStatus(sagaId, SagaStatus.PROCESSING)

        if (approvalOutboxMessage == null) {
            logAlreadyProcessed(data)
            return
        }

        logger.info("Cancelling order with id: {}", data.orderId)
        val order = findOrder(data.orderId)
        val orderCancellingEvent = orderDomainService.initiateCancel(order, data.failureMessages)
        orderRepository.save(order)

        val sagaStatus = order.orderStatus.toSagaStatus() // CANCELLING -> COMPENSATING
        restaurantApprovalOutbox.save(approvalOutboxMessage.updatedWith(order, sagaStatus))
        // The payment row is reused for the refund request: the unique index on (type, saga_id, saga_status)
        // allows a single row per status, so a second payment row could never reach a final status with it.
        paymentOutbox.replaceRequest(
            findPaymentOutboxMessage(sagaId).updatedWith(order, sagaStatus),
            orderCancellingEvent.toRefundRequest(),
        )
        logger.info("Order with id: {} is cancelling, refund request added to the outbox, failure messages: {}",
            data.orderId, data.failureMessages.joinToString(","))
    }

    /** After the payment step, the saga's payment row is in PROCESSING. */
    private fun findPaymentOutboxMessage(sagaId: UUID): PaymentOutboxMessage =
        paymentOutbox.findBySagaIdAndSagaStatus(sagaId, SagaStatus.PROCESSING)
            ?: throw OrderDomainException("Payment outbox message for saga id $sagaId is not in PROCESSING status")

    private fun logAlreadyProcessed(data: RestaurantApprovalResponse) {
        logger.info("Approval response with saga id: {} and status {} is already processed", data.sagaId, data.orderApprovalStatus)
    }

    private fun findOrder(orderId: String): Order =
        orderRepository.findById(OrderId(UUID.fromString(orderId))) ?: run {
            logger.error("Order with id {} not found", orderId)
            throw OrderNotFoundException("Order with id $orderId not found")
        }
}
