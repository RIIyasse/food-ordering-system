package com.ilyasse.foodordering.order.application.usecase.createorder

import com.ilyasse.foodordering.common.domain.valueobject.OrderPreferences
import com.ilyasse.foodordering.order.application.port.output.ai.OrderNoteInterpreter
import com.ilyasse.foodordering.order.application.usecase.createorder.dto.CreateOrderCommand
import com.ilyasse.foodordering.order.application.usecase.createorder.dto.CreateOrderResponse
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import org.springframework.validation.annotation.Validated

@Service
@Validated // applies the @Valid constraints declared on CreateOrderUseCase
internal class CreateOrderService(
    private val createOrderTransaction: CreateOrderTransaction,
    private val orderNoteInterpreter: OrderNoteInterpreter
) : CreateOrderUseCase {
    private val logger = LoggerFactory.getLogger(javaClass)

    override fun createOrder(createOrderCommand: CreateOrderCommand): CreateOrderResponse {
        val orderPreferences = interpretOrderNotes(createOrderCommand.orderNotes)
        // The order, its saga and its payment request are saved together in one transaction.
        val orderCreatedEvent = createOrderTransaction.persistOrderAndStartSaga(createOrderCommand, orderPreferences)
        logger.info("Order is created with id {}", orderCreatedEvent.aggregateId)
        return CreateOrderResponse(orderCreatedEvent.getTrackingId(), orderCreatedEvent.getOrderStatus(), "Order created successfully")
    }

    /** Preferences are a nice-to-have: if the notes cannot be interpreted, the order is created without them. */
    private fun interpretOrderNotes(orderNotes: String?): OrderPreferences? {
        if (orderNotes.isNullOrBlank()) return null
        return runCatching { orderNoteInterpreter.interpret(orderNotes) }
            .onFailure { logger.warn("Failed to interpret order notes, creating the order without preferences", it) }
            .getOrNull()
    }
}
