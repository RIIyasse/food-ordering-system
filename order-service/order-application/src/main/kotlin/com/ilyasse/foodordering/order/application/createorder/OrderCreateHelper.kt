package com.ilyasse.foodordering.order.application.createorder

import com.ilyasse.foodordering.common.domain.valueobject.OrderPreferences
import com.ilyasse.foodordering.order.application.port.input.usecase.dto.createorder.CreateOrderCommand
import com.ilyasse.foodordering.order.application.mapper.OrderDataMapper
import com.ilyasse.foodordering.order.application.port.output.persistence.CustomerRepository
import com.ilyasse.foodordering.order.application.port.output.persistence.OrderRepository
import com.ilyasse.foodordering.order.application.port.output.persistence.RestaurantRepository
import com.ilyasse.foodordering.order.domain.OrderDomainService
import com.ilyasse.foodordering.order.domain.entity.Order
import com.ilyasse.foodordering.order.domain.entity.Restaurant
import com.ilyasse.foodordering.order.domain.event.OrderCreatedEvent
import com.ilyasse.foodordering.order.domain.exception.OrderDomainException
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.util.*

@Component
internal class OrderCreateHelper(
    private val orderDomainService: OrderDomainService,
    private val orderRepository: OrderRepository,
    private val customerRepository: CustomerRepository,
    private val restaurantRepository: RestaurantRepository,
    private val orderDataMapper: OrderDataMapper,
) {


    private val logger = LoggerFactory.getLogger(javaClass)

    @Transactional
    fun persistOrder(createOrderCommand: CreateOrderCommand, orderPreferences: OrderPreferences?): OrderCreatedEvent {
        checkCustomer(createOrderCommand.customerId)
        val restaurant = checkRestaurant(createOrderCommand)
        val order = orderDataMapper.createOrderCommandToOrder(createOrderCommand)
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
        val restaurant = orderDataMapper.createOrderCommandToRestaurant(createOrderCommand)
        return restaurantRepository.findRestaurantInformation(restaurant) ?: run {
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