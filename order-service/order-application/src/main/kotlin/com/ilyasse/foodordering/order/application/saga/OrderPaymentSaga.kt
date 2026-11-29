package com.ilyasse.foodordering.order.application.saga

import com.ilyasse.foodordering.common.domain.ddd.event.EmptyEvent
import com.ilyasse.foodordering.common.domain.valueobject.OrderId
import com.ilyasse.foodordering.order.application.messaging.paymentresponse.dto.PaymentResponse
import com.ilyasse.foodordering.order.application.port.output.persistence.OrderRepository
import com.ilyasse.foodordering.order.domain.OrderDomainService
import com.ilyasse.foodordering.order.domain.entity.Order
import com.ilyasse.foodordering.order.domain.event.OrderPaidEvent
import com.ilyasse.foodordering.order.domain.exception.OrderNotFoundException
import com.ilyasse.foodordering.saga.SagaStep
import org.slf4j.Logger
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

/**
 * Payment step of the order saga (see docs/saga.md).
 *
 * - [process]: payment completed, PENDING -> PAID. Returns the [OrderPaidEvent] sent to restaurant-service.
 * - [compensate]: payment failed (PENDING -> CANCELLED) or refunded (CANCELLING -> CANCELLED).
 *   The saga ends there, so there is no event to send.
 *
 * The caller publishes the returned event once the transaction has committed.
 */
@Component
class OrderPaymentSaga(
    private val orderDomainService: OrderDomainService,
    private val orderRepository: OrderRepository,
) : SagaStep<PaymentResponse, OrderPaidEvent, EmptyEvent> {

    private val logger: Logger = LoggerFactory.getLogger(javaClass)

    @Transactional
    override fun process(data: PaymentResponse): OrderPaidEvent {
        logger.info("Completing payment for order with id: {}", data.orderId)
        val order = findOrder(data.orderId)
        val orderPaidEvent = orderDomainService.payOrder(order)
        orderRepository.save(order)
        logger.info("Order with id: {} is paid", data.orderId)
        return orderPaidEvent
    }

    @Transactional
    override fun compensate(data: PaymentResponse): EmptyEvent {
        logger.info("Cancelling order with id: {}", data.orderId)
        val order = findOrder(data.orderId)
        orderDomainService.cancelOrder(order, data.failureMessages)
        orderRepository.save(order)
        logger.info("Order with id: {} is cancelled", data.orderId)
        return EmptyEvent
    }

    private fun findOrder(orderId: String): Order =
        orderRepository.findById(OrderId(UUID.fromString(orderId))) ?: run {
            logger.error("Order with id {} not found", orderId)
            throw OrderNotFoundException("Order with id $orderId not found")
        }
}
