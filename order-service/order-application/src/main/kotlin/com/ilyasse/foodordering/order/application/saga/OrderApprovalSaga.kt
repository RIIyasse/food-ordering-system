package com.ilyasse.foodordering.order.application.saga

import com.ilyasse.foodordering.common.domain.ddd.event.EmptyEvent
import com.ilyasse.foodordering.common.domain.valueobject.OrderId
import com.ilyasse.foodordering.order.application.messaging.restaurantresponse.dto.RestaurantApprovalResponse
import com.ilyasse.foodordering.order.application.port.output.persistence.OrderRepository
import com.ilyasse.foodordering.order.domain.OrderDomainService
import com.ilyasse.foodordering.order.domain.entity.Order
import com.ilyasse.foodordering.order.domain.event.OrderCancellingEvent
import com.ilyasse.foodordering.order.domain.exception.OrderNotFoundException
import com.ilyasse.foodordering.saga.SagaStep
import org.slf4j.Logger
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

/**
 * Restaurant approval step of the order saga (see docs/saga.md).
 *
 * - [process]: the restaurant approved, PAID -> APPROVED. The saga ends there, so there is no event to send.
 * - [compensate]: the restaurant rejected, PAID -> CANCELLING. Returns the [OrderCancellingEvent] sent to
 *   payment-service to refund the customer; [OrderPaymentSaga.compensate] ends the order once the refund is done.
 *
 * The caller publishes the returned event once the transaction has committed.
 */
@Component
class OrderApprovalSaga(
    private val orderDomainService: OrderDomainService,
    private val orderRepository: OrderRepository,
) : SagaStep<RestaurantApprovalResponse, EmptyEvent, OrderCancellingEvent> {

    private val logger: Logger = LoggerFactory.getLogger(javaClass)

    @Transactional
    override fun process(data: RestaurantApprovalResponse): EmptyEvent {
        logger.info("Approving order with id: {}", data.orderId)
        val order = findOrder(data.orderId)
        orderDomainService.approveOrder(order)
        orderRepository.save(order)
        logger.info("Order with id: {} is approved", data.orderId)
        return EmptyEvent
    }

    @Transactional
    override fun compensate(data: RestaurantApprovalResponse): OrderCancellingEvent {
        logger.info("Cancelling order with id: {}", data.orderId)
        val order = findOrder(data.orderId)
        val orderCancellingEvent = orderDomainService.initCancel(order, data.failureMessages)
        orderRepository.save(order)
        logger.info("Order with id: {} is cancelling", data.orderId)
        return orderCancellingEvent
    }

    private fun findOrder(orderId: String): Order =
        orderRepository.findById(OrderId(UUID.fromString(orderId))) ?: run {
            logger.error("Order with id {} not found", orderId)
            throw OrderNotFoundException("Order with id $orderId not found")
        }
}
