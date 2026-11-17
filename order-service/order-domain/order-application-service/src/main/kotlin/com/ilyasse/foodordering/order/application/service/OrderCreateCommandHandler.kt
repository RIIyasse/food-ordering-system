package com.ilyasse.foodordering.order.application.service

import com.ilyasse.foodordering.order.application.service.dto.create.CreateOrderCommand
import com.ilyasse.foodordering.order.application.service.dto.create.CreateOrderResponse
import com.ilyasse.foodordering.order.application.service.mapper.OrderDataMapper
import com.ilyasse.foodordering.order.application.service.ports.output.repository.CustomerRepository
import com.ilyasse.foodordering.order.application.service.ports.output.repository.OrderRepository
import com.ilyasse.foodordering.order.application.service.ports.output.repository.RestaurantRepository
import com.ilyasse.foodordering.order.domain.core.OrderDomainService
import com.ilyasse.foodordering.order.domain.core.entity.Order
import com.ilyasse.foodordering.order.domain.core.entity.Restaurant
import com.ilyasse.foodordering.order.domain.core.event.OrderCreatedEvent
import com.ilyasse.foodordering.order.domain.core.exception.OrderDomainException
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.util.*

@Component
class OrderCreateCommandHandler(
    private val orderDomainService: OrderDomainService,
    private val orderRepository: OrderRepository,
    private val customerRepository: CustomerRepository,
    private val restaurantRepository: RestaurantRepository,
    private val orderDataMapper: OrderDataMapper,
) {
    private val logger = LoggerFactory.getLogger(javaClass)

    @Transactional
    fun createOrder(createOrderCommand: CreateOrderCommand): CreateOrderResponse {
        checkCustomer(createOrderCommand.customerID)
        val restaurant = checkRestaurant(createOrderCommand)
        val order = orderDataMapper.createOrderCommandToOrder(createOrderCommand)
        val orderCreatedEvent : OrderCreatedEvent = orderDomainService.validateAndInitiateOrder(order, restaurant)
        val savedOrder = saveOrder(order)
        logger.info("Order with id {} is created", savedOrder.id.value)
        return orderDataMapper.orderToCreateOrderResponse(savedOrder, "Order created successfully")
    }

    private fun checkCustomer(customerID: UUID) {
        if (customerRepository.findCustomer(customerID) == null) {
            logger.warn("Customer with id {} not found", customerID)
            throw OrderDomainException("Customer with id $customerID not found")
        }
    }

    private fun checkRestaurant(createOrderCommand: CreateOrderCommand): Restaurant {
        val restaurant = orderDataMapper.createOrderCommandToRestaurant(createOrderCommand)
        return restaurantRepository.findRestaurantInformation(restaurant) ?: run {
            logger.warn("Restaurant with id {} not found", createOrderCommand.restaurantID)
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
