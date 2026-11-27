package com.ilyasse.foodordering.order.application.createorder

import com.ilyasse.foodordering.common.domain.valueobject.OrderPreferences
import com.ilyasse.foodordering.order.application.port.input.usecase.dto.createorder.CreateOrderCommand
import com.ilyasse.foodordering.order.application.port.input.usecase.dto.createorder.CreateOrderResponse
import com.ilyasse.foodordering.order.application.mapper.OrderDataMapper
import com.ilyasse.foodordering.order.application.port.output.ai.OrderNoteInterpreter
import com.ilyasse.foodordering.order.application.port.output.messaging.OrderCreatedPaymentRequestMessagePublisher
import org.slf4j.LoggerFactory
import com.ilyasse.foodordering.order.application.port.input.usecase.CreateOrderUseCase
import org.springframework.stereotype.Service
import org.springframework.validation.annotation.Validated

@Service
@Validated // applies the @Valid constraints declared on CreateOrderUseCase
internal class CreateOrderService(
    private val orderCreateHelper: OrderCreateHelper,
    private val orderDataMapper: OrderDataMapper,
    private val orderCreatedPaymentRequestMessagePublisher: OrderCreatedPaymentRequestMessagePublisher,
    private val orderNoteInterpreter: OrderNoteInterpreter,
) : CreateOrderUseCase {
    private val logger = LoggerFactory.getLogger(javaClass)

    override fun createOrder(createOrderCommand: CreateOrderCommand): CreateOrderResponse {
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
