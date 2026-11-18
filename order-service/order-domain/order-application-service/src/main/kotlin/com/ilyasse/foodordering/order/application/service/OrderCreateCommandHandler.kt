package com.ilyasse.foodordering.order.application.service

import com.ilyasse.foodordering.order.application.service.dto.create.CreateOrderCommand
import com.ilyasse.foodordering.order.application.service.dto.create.CreateOrderResponse
import com.ilyasse.foodordering.order.application.service.mapper.OrderDataMapper
import com.ilyasse.foodordering.order.application.service.ports.output.publisher.payment.OrderCreatedPaymentRequestMessagePublisher
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component

@Component
class OrderCreateCommandHandler(
    private val orderCreateHelper: OrderCreateHelper,
    private val orderDataMapper: OrderDataMapper,
    private val orderCreatedPaymentRequestMessagePublisher: OrderCreatedPaymentRequestMessagePublisher,
) {
    private val logger = LoggerFactory.getLogger(javaClass)

    fun createOrder(createOrderCommand: CreateOrderCommand): CreateOrderResponse {
       val orderCreatedEvent = orderCreateHelper.persistOrder(createOrderCommand)
        logger.info("order is created with id {} ", orderCreatedEvent.aggregateId)
        orderCreatedPaymentRequestMessagePublisher.publish(orderCreatedEvent)
        return orderDataMapper.orderToCreateOrderResponse(orderCreatedEvent.order, "Order created successfully")
    }
}
