package com.ilyasse.foodordering.order.application.usecase.createorder

import com.ilyasse.foodordering.common.domain.valueobject.OrderPreferences
import com.ilyasse.foodordering.order.application.outbox.payment.PaymentOutbox
import com.ilyasse.foodordering.order.application.outbox.payment.toPaymentRequest
import com.ilyasse.foodordering.order.application.saga.toSagaStatus
import com.ilyasse.foodordering.order.application.usecase.createorder.dto.CreateOrderCommand
import com.ilyasse.foodordering.order.application.port.output.persistence.CustomerRepository
import com.ilyasse.foodordering.order.application.port.output.persistence.OrderRepository
import com.ilyasse.foodordering.order.application.port.output.persistence.RestaurantRepository
import com.ilyasse.foodordering.order.domain.OrderDomainService
import com.ilyasse.foodordering.order.domain.entity.Order
import com.ilyasse.foodordering.order.domain.entity.Restaurant
import com.ilyasse.foodordering.order.domain.event.OrderCreatedEvent
import com.ilyasse.foodordering.order.domain.exception.OrderDomainException
import com.ilyasse.foodordering.outbox.OutboxStatus
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

/**
 * The transactional part of creating an order. It is a separate bean from [CreateOrderService] so that the
 * order notes are interpreted (a slow call to an outside AI service) before the transaction opens.
 */
@Component
internal class CreateOrderTransaction(
    private val orderDomainService: OrderDomainService,
    private val orderRepository: OrderRepository,
    private val customerRepository: CustomerRepository,
    private val restaurantRepository: RestaurantRepository,
    private val paymentOutbox: PaymentOutbox,
) {


    private val logger = LoggerFactory.getLogger(javaClass)

    /** Saves the order and its payment outbox message in one transaction, so neither exists without the other. */
    @Transactional
    fun persistOrderAndOutbox(createOrderCommand: CreateOrderCommand, orderPreferences: OrderPreferences?): OrderCreatedEvent {
        val orderCreatedEvent = persistOrder(createOrderCommand, orderPreferences)
        paymentOutbox.addRequest(
            orderCreatedEvent.toPaymentRequest(),
            orderCreatedEvent.getOrderStatus(),
            orderCreatedEvent.getOrderStatus().toSagaStatus(),
            OutboxStatus.STARTED,
            UUID.randomUUID()
        )
        return orderCreatedEvent
    }

    private fun persistOrder(createOrderCommand: CreateOrderCommand, orderPreferences: OrderPreferences?): OrderCreatedEvent {
        checkCustomer(createOrderCommand.customerId)
        val restaurant = checkRestaurant(createOrderCommand)
        val order = createOrderCommand.toDomain()
        orderPreferences?.let(order::updateOrderPreferences)
        val orderCreatedEvent: OrderCreatedEvent = orderDomainService.validateAndInitiateOrder(order, restaurant)
        saveOrder(order)
        return orderCreatedEvent;
    }

    private fun checkCustomer(customerId: UUID) {
        if (customerRepository.findCustomer(customerId) == null) {
            logger.error("Customer with id {} not found", customerId)
            throw OrderDomainException("Customer with id $customerId not found")
        }
    }

    private fun checkRestaurant(createOrderCommand: CreateOrderCommand): Restaurant {
        return restaurantRepository.findRestaurantInformation(createOrderCommand.toRestaurant()) ?: run {
            logger.error("Restaurant with id {} not found", createOrderCommand.restaurantId)
            throw OrderDomainException("Restaurant with id ${createOrderCommand.restaurantId} not found")
        }
    }

    private fun saveOrder(order: Order): Order {
        val orderResult: Order = orderRepository.save(order)
        if (orderResult == null) {
            logger.error("Could not save order")
            throw OrderDomainException("Unable to save the order")
        }
        logger.info("Order with id {} saved", orderResult.id)
        return orderResult;

    }


}