package com.ilyasse.foodordering.order.application.messaging.paymentresponse

import com.ilyasse.foodordering.order.application.messaging.paymentresponse.dto.PaymentResponse
import com.ilyasse.foodordering.order.application.port.output.messaging.OrderPaidRestaurantRequestMessagePublisher
import com.ilyasse.foodordering.order.application.saga.OrderPaymentSaga
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import org.springframework.validation.annotation.Validated

/**
 * Runs the payment step of the order saga. The events are published here, after the saga step has
 * committed, so the other services never hear about an order change that was rolled back.
 */
@Validated
@Service
internal class PaymentResponseHandler(
    private val orderPaymentSaga: OrderPaymentSaga,
    private val orderPaidRestaurantRequestMessagePublisher: OrderPaidRestaurantRequestMessagePublisher,
) : PaymentResponseMessageListener {

    private val logger = LoggerFactory.getLogger(javaClass)

    override fun paymentCompleted(paymentResponse: PaymentResponse) {
        val orderPaidEvent = orderPaymentSaga.process(paymentResponse)
        logger.info("Publishing OrderPaidEvent for order id: {}", paymentResponse.orderId)
        orderPaidRestaurantRequestMessagePublisher.publish(orderPaidEvent)
    }

    override fun paymentFailed(paymentResponse: PaymentResponse) {
        orderPaymentSaga.compensate(paymentResponse)
        logger.info("Order with id: {} is cancelled, its payment failed with failure messages: {}",
            paymentResponse.orderId, paymentResponse.failureMessages)
    }

    override fun paymentRefunded(paymentResponse: PaymentResponse) {
        orderPaymentSaga.compensate(paymentResponse)
        logger.info("Order with id: {} is cancelled, its payment was refunded", paymentResponse.orderId)
    }
}
