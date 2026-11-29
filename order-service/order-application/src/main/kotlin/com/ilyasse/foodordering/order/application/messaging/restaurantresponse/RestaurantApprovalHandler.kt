package com.ilyasse.foodordering.order.application.messaging.restaurantresponse

import com.ilyasse.foodordering.order.application.messaging.restaurantresponse.dto.RestaurantApprovalResponse
import com.ilyasse.foodordering.order.application.port.output.messaging.OrderCancellingPaymentRequestMessagePublisher
import com.ilyasse.foodordering.order.application.saga.OrderApprovalSaga
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import org.springframework.validation.annotation.Validated

/**
 * Runs the approval step of the order saga. As in [com.ilyasse.foodordering.order.application.messaging.paymentresponse.PaymentResponseHandler],
 * the event is published after the saga step has committed.
 */
@Validated
@Service
internal class RestaurantApprovalHandler(
    private val orderApprovalSaga: OrderApprovalSaga,
    private val orderCancellingPaymentRequestMessagePublisher: OrderCancellingPaymentRequestMessagePublisher,
) : RestaurantResponseMessageListener {

    private val logger = LoggerFactory.getLogger(javaClass)

    override fun orderApproved(restaurantApprovalResponse: RestaurantApprovalResponse) {
        orderApprovalSaga.process(restaurantApprovalResponse)
        logger.info("Order is approved for order id: {}", restaurantApprovalResponse.orderId)
    }

    override fun orderRejected(restaurantApprovalResponse: RestaurantApprovalResponse) {
        val orderCancellingEvent = orderApprovalSaga.compensate(restaurantApprovalResponse)
        logger.info("Order is rejected for order id: {} with failure messages: {}, asking payment-service for a refund",
            restaurantApprovalResponse.orderId, restaurantApprovalResponse.failureMessages.joinToString(","))
        orderCancellingPaymentRequestMessagePublisher.publish(orderCancellingEvent)
    }
}
