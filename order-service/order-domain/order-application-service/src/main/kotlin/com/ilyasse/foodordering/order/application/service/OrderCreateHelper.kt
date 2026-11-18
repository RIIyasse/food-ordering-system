package com.ilyasse.foodordering.order.application.service

import com.ilyasse.foodordering.common.domain.valueobject.OrderPreferences
import com.ilyasse.foodordering.order.application.service.dto.create.CreateOrderCommand
import com.ilyasse.foodordering.order.application.service.mapper.OrderDataMapper
import com.ilyasse.foodordering.order.application.service.ports.output.ai.OrderNoteInterpreter
import com.ilyasse.foodordering.order.application.service.ports.output.repository.CustomerRepository
import com.ilyasse.foodordering.order.application.service.ports.output.repository.OrderRepository
import com.ilyasse.foodordering.order.application.service.ports.output.repository.RestaurantRepository
import com.ilyasse.foodordering.order.domain.core.OrderDomainServiceImpl
import com.ilyasse.foodordering.order.domain.core.entity.Order
import com.ilyasse.foodordering.order.domain.core.entity.Restaurant
import com.ilyasse.foodordering.order.domain.core.event.OrderCreatedEvent
import com.ilyasse.foodordering.order.domain.core.exception.OrderDomainException
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.util.*

@Component
class OrderCreateHelper(
    private val orderDomainService: OrderDomainServiceImpl,
    private val orderRepository: OrderRepository,
    private val customerRepository: CustomerRepository,
    private val restaurantRepository: RestaurantRepository,
    private val orderDataMapper: OrderDataMapper,
    private val orderNoteInterpreter: OrderNoteInterpreter
) {


    private val logger = LoggerFactory.getLogger(javaClass)

    @Transactional
    fun persistOrder(createOrderCommand: CreateOrderCommand): OrderCreatedEvent {
        checkCustomer(createOrderCommand.customerID)
        val restaurant = checkRestaurant(createOrderCommand)
        val order = orderDataMapper.createOrderCommandToOrder(createOrderCommand)
        updateOrderPreferences(createOrderCommand, order)
        val orderCreatedEvent: OrderCreatedEvent = orderDomainService.validateAndInitiateOrder(order, restaurant)
        saveOrder(order)
        return orderCreatedEvent;
    }

    private fun updateOrderPreferences(
        createOrderCommand: CreateOrderCommand,
        order: Order
    ) {
        if (createOrderCommand.orderNotes.isNullOrBlank()) return

        runCatching { orderNoteInterpreter.interpret(createOrderCommand.orderNotes) }
            .onSuccess { order.updateOrderPreferences(it) }
            .onFailure { logger.warn("Failed to interpret order notes for order {}, skipping preferences", order.id, it) }
    }

    private fun checkCustomer(customerID: UUID) {
        if (customerRepository.findCustomer(customerID) == null) {
            logger.error("Customer with id {} not found", customerID)
            throw OrderDomainException("Customer with id $customerID not found")
        }
    }

    private fun checkRestaurant(createOrderCommand: CreateOrderCommand): Restaurant {
        val restaurant = orderDataMapper.createOrderCommandToRestaurant(createOrderCommand)
        return restaurantRepository.findRestaurantInformation(restaurant) ?: run {
            logger.error("Restaurant with id {} not found", createOrderCommand.restaurantID)
            throw OrderDomainException("Restaurant with id ${createOrderCommand.restaurantID} not found")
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