package com.ilyasse.foodordering.order.application.service

import com.ilyasse.foodordering.common.domain.valueobject.OrderStatus
import com.ilyasse.foodordering.order.application.service.dto.create.CreateOrderCommand
import com.ilyasse.foodordering.order.application.service.fixtures.CreateOrderCommandBuilder
import com.ilyasse.foodordering.order.application.service.fixtures.createOrderCommand
import com.ilyasse.foodordering.order.application.service.fixtures.customer
import com.ilyasse.foodordering.order.application.service.fixtures.product
import com.ilyasse.foodordering.order.application.service.fixtures.restaurant
import com.ilyasse.foodordering.order.application.service.ports.input.service.OrderApplicationService
import com.ilyasse.foodordering.order.application.service.ports.output.publisher.payment.OrderCreatedPaymentRequestMessagePublisher
import com.ilyasse.foodordering.order.application.service.ports.output.repository.CustomerRepository
import com.ilyasse.foodordering.order.application.service.ports.output.repository.OrderRepository
import com.ilyasse.foodordering.order.application.service.ports.output.repository.RestaurantRepository
import com.ilyasse.foodordering.order.domain.core.entity.Order
import com.ilyasse.foodordering.order.domain.core.event.OrderCreatedEvent
import com.ilyasse.foodordering.order.domain.core.exception.OrderDomainException
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatExceptionOfType
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.argThat
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.inOrder
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import java.util.UUID

@SpringBootTest(classes = [OrderTestConfiguration::class])
class OrderApplicationServiceTest(
    @Autowired private val orderApplicationService: OrderApplicationService,
    @Autowired private val customerRepository: CustomerRepository,
    @Autowired private val restaurantRepository: RestaurantRepository,
    @Autowired private val orderRepository: OrderRepository,
    @Autowired private val orderCreatedPublisher: OrderCreatedPaymentRequestMessagePublisher,
) {
    // JUnit creates a new test instance per test, so these are fresh for every test.
    private val customer = customer()
    private val burger = product(name = "burger", price = "50.00")
    private val pizza = product(name = "pizza", price = "50.00")
    private val restaurant = restaurant { products(burger, pizza) }

    @BeforeEach
    fun stubRepositories() {
        // The mocks are singleton beans of OrderTestConfiguration: clear what earlier tests recorded.
        reset(customerRepository, restaurantRepository, orderRepository, orderCreatedPublisher)

        whenever(customerRepository.findCustomer(customer.id.value)).thenReturn(customer)
        whenever(restaurantRepository.findRestaurantInformation(argThat { id == restaurant.id }))
            .thenReturn(restaurant)
        // Hand back the order the service saves, so assertions see what the service produced.
        whenever(orderRepository.save(any())).thenAnswer { it.arguments[0] as Order }
    }

    @Test
    fun `creates order with PENDING status`() {
        val response = orderApplicationService.createOrder(validOrder())

        assertThat(response.orderStatus).isEqualTo(OrderStatus.PENDING)
        assertThat(response.message).isEqualTo("Order created successfully")
    }

    @Test
    fun `saves the order then publishes OrderCreatedEvent`() {
        val response = orderApplicationService.createOrder(validOrder())

        val savedOrder = argumentCaptor<Order>()
        val publishedEvent = argumentCaptor<OrderCreatedEvent>()
        inOrder(orderRepository, orderCreatedPublisher) {
            verify(orderRepository).save(savedOrder.capture())
            verify(orderCreatedPublisher).publish(publishedEvent.capture())
        }
        assertThat(savedOrder.firstValue.trackingID.value).isEqualTo(response.orderTrackingId)
        assertThat(savedOrder.firstValue.customerID).isEqualTo(customer.id)
        assertThat(savedOrder.firstValue.restaurantID).isEqualTo(restaurant.id)
        assertThat(publishedEvent.firstValue.order).isEqualTo(savedOrder.firstValue)
    }

    @Test
    fun `rejects order when total price does not match the items`() {
        assertOrderRejected(order {
            item(burger, quantity = 1)
            item(pizza, quantity = 3)
            totalPrice = "250.00" // items add up to 200.00
        })
    }

    @Test
    fun `rejects order when an item price differs from the restaurant's`() {
        assertOrderRejected(order {
            item(burger, quantity = 1, price = "60.00") // the restaurant sells it at 50.00
            item(pizza, quantity = 3)
        })
    }

    @Test
    fun `rejects order when restaurant is inactive`() {
        val closedRestaurant = restaurant {
            id = restaurant.id.value
            active = false
            products(burger, pizza)
        }
        whenever(restaurantRepository.findRestaurantInformation(any())).thenReturn(closedRestaurant)

        assertOrderRejected(validOrder())
    }

    @Test
    fun `rejects order when customer does not exist`() {
        assertOrderRejected(validOrder { customerId = UUID.randomUUID() })
    }

    @Test
    fun `rejects order when restaurant does not exist`() {
        assertOrderRejected(validOrder { restaurantId = UUID.randomUUID() })
    }

    /** An order from the known customer to the known restaurant, with the items given in [block]. */
    private fun order(block: CreateOrderCommandBuilder.() -> Unit): CreateOrderCommand = createOrderCommand {
        customerId = customer.id.value
        restaurantId = restaurant.id.value
        block()
    }

    /** A valid order of 1 burger and 3 pizzas; [overrides] can change the customer or restaurant. */
    private fun validOrder(overrides: CreateOrderCommandBuilder.() -> Unit = {}): CreateOrderCommand = order {
        item(burger, quantity = 1)
        item(pizza, quantity = 3)
        overrides()
    }

    private fun assertOrderRejected(command: CreateOrderCommand) {
        assertThatExceptionOfType(OrderDomainException::class.java)
            .isThrownBy { orderApplicationService.createOrder(command) }
        verify(orderRepository, never()).save(any())
        verifyNoInteractions(orderCreatedPublisher)
    }
}
