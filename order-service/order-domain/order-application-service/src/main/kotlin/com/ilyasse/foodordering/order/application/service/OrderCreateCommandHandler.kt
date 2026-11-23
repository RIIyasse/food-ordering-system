package com.ilyasse.foodordering.order.application.service

import com.ilyasse.foodordering.common.domain.valueobject.OrderPreferences
import com.ilyasse.foodordering.order.application.service.dto.create.CreateOrderCommand
import com.ilyasse.foodordering.order.application.service.dto.create.CreateOrderResponse
import com.ilyasse.foodordering.order.application.service.mapper.OrderDataMapper
import com.ilyasse.foodordering.order.application.service.ports.output.ai.OrderNoteInterpreter
import com.ilyasse.foodordering.order.application.service.ports.output.publisher.payment.OrderCreatedPaymentRequestMessagePublisher
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component

@Component
class OrderCreateCommandHandler(
    private val orderCreateHelper: OrderCreateHelper,
    private val orderDataMapper: OrderDataMapper,
    private val orderCreatedPaymentRequestMessagePublisher: OrderCreatedPaymentRequestMessagePublisher,
    private val orderNoteInterpreter: OrderNoteInterpreter,
) {
    private val logger = LoggerFactory.getLogger(javaClass)

    fun createOrder(createOrderCommand: CreateOrderCommand): CreateOrderResponse {
        // Called before the transaction starts, so no database connection is held while the LLM answers.
        val orderPreferences = interpretOrderNotes(createOrderCommand.orderNotes)
        val orderCreatedEvent = orderCreateHelper.persistOrder(createOrderCommand, orderPreferences)
        logger.info("order is created with id {} ", orderCreatedEvent.aggregateId)
        orderCreatedPaymentRequestMessagePublisher.publish(orderCreatedEvent)
        return orderDataMapper.orderToCreateOrderResponse(orderCreatedEvent.order, "Order created successfully")
    }

    /** Preferences are a nice-to-have: if the notes cannot be interpreted, the order is created without them. */
    private fun interpretOrderNotes(orderNotes: String?): OrderPreferences? {
        if (orderNotes.isNullOrBlank()) return null
        return runCatching { orderNoteInterpreter.interpret(orderNotes) }
            .onFailure { logger.warn("Failed to interpret order notes, creating the order without preferences", it) }
            .getOrNull()
    }
}
