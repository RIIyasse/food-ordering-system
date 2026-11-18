package com.ilyasse.foodordering.order.application.service

import com.ilyasse.foodordering.common.domain.valueobject.CustomerID
import com.ilyasse.foodordering.common.domain.valueobject.OrderPreferences
import com.ilyasse.foodordering.common.domain.valueobject.OrderStatus
import com.ilyasse.foodordering.common.domain.valueobject.RestaurantID
import com.ilyasse.foodordering.order.application.service.dto.create.CreateOrderCommand
import com.ilyasse.foodordering.order.application.service.mapper.OrderDataMapper
import com.ilyasse.foodordering.order.application.service.fixtures.CreateOrderCommandBuilder
import com.ilyasse.foodordering.order.application.service.fixtures.createOrderCommand
import com.ilyasse.foodordering.order.application.service.fixtures.customer
import com.ilyasse.foodordering.order.application.service.fixtures.orderPreferences
import com.ilyasse.foodordering.order.application.service.fixtures.product
import com.ilyasse.foodordering.order.application.service.fixtures.restaurant
import com.ilyasse.foodordering.order.application.service.ports.input.service.OrderApplicationService
import com.ilyasse.foodordering.order.application.service.ports.output.ai.OrderNoteInterpreter
import com.ilyasse.foodordering.order.application.service.ports.output.publisher.payment.OrderCreatedPaymentRequestMessagePublisher
import com.ilyasse.foodordering.order.application.service.ports.output.repository.CustomerRepository
import com.ilyasse.foodordering.order.application.service.ports.output.repository.OrderRepository
import com.ilyasse.foodordering.order.application.service.ports.output.repository.RestaurantRepository
import com.ilyasse.foodordering.order.domain.core.OrderDomainServiceImpl
import com.ilyasse.foodordering.order.domain.core.entity.Order
import com.ilyasse.foodordering.order.domain.core.event.OrderCreatedEvent
import com.ilyasse.foodordering.order.domain.core.exception.OrderDomainException
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatExceptionOfType
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.NullSource
import org.junit.jupiter.params.provider.ValueSource
import org.mockito.kotlin.any
import org.mockito.kotlin.argThat
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever
import java.util.UUID

/**
 * Tests the create-order use case at the hexagon's boundary: a command goes into the input port,
 * and the test checks the response and what reached the output ports. The domain is the real one.
 *
 * No Spring here: the service is built by hand from the real classes, with mocks only for the output
 * ports, so the tests start in milliseconds instead of waiting for an application context. Checking
 * that Spring wires the real adapters together belongs to order-container, where they exist.
 */
class OrderApplicationServiceTest {
    // JUnit creates a new test instance per test, so every test gets fresh mocks: nothing leaks between tests.
    private val customerRepository: CustomerRepository = mock()
    private val restaurantRepository: RestaurantRepository = mock()
    private val orderRepository: OrderRepository = mock()
    private val orderCreatedPublisher: OrderCreatedPaymentRequestMessagePublisher = mock()
    private val orderNoteInterpreter: OrderNoteInterpreter = mock()

    private val orderDataMapper = OrderDataMapper()
    private val orderApplicationService: OrderApplicationService = OrderApplicationServiceImpl(
        orderCreateCommandHandler = OrderCreateCommandHandler(
            orderCreateHelper = OrderCreateHelper(
                orderDomainService = OrderDomainServiceImpl(),
                orderRepository = orderRepository,
                customerRepository = customerRepository,
                restaurantRepository = restaurantRepository,
                orderDataMapper = orderDataMapper,
                orderNoteInterpreter = orderNoteInterpreter,
            ),
            orderDataMapper = orderDataMapper,
            orderCreatedPaymentRequestMessagePublisher = orderCreatedPublisher,
        ),
        orderTrackCommandHandler = OrderTrackCommandHandler(orderRepository, orderDataMapper),
    )

    private val customer = customer()
    private val burger = product(name = "burger", price = "50.00")
    private val pizza = product(name = "pizza", price = "50.00")
    private val restaurant = restaurant { products(burger, pizza) }

    /** The orders as they were when saved, in save order. */
    private val savedOrders = mutableListOf<SavedOrder>()

    /** The orders that had been saved when each event was published. */
    private val savedWhenPublished = mutableListOf<List<SavedOrder>>()

    @BeforeEach
    fun stubPorts() {
        whenever(customerRepository.findCustomer(customer.id.value)).thenReturn(customer)
        whenever(restaurantRepository.findRestaurantInformation(argThat { id == restaurant.id }))
            .thenReturn(restaurant)
        // Order is mutable: record its state at save time, so a change made after the save
        // (which a real database would never see) cannot make an assertion pass.
        whenever(orderRepository.save(any())).thenAnswer {
            val order = it.arguments[0] as Order
            savedOrders += SavedOrder.of(order)
            order
        }
        whenever(orderCreatedPublisher.publish(any())).thenAnswer {
            savedWhenPublished += savedOrders.toList()
            Unit
        }
    }

    @Test
    fun `saves the order as PENDING and returns its tracking id`() {
        val response = orderApplicationService.createOrder(validOrder())

        val saved = savedOrders.single()
        assertThat(saved.customerID).isEqualTo(customer.id)
        assertThat(saved.restaurantID).isEqualTo(restaurant.id)
        assertThat(saved.status).isEqualTo(OrderStatus.PENDING)
        assertThat(response.orderTrackingId).isEqualTo(saved.trackingID)
        assertThat(response.orderStatus).isEqualTo(OrderStatus.PENDING)
    }

    @Test
    fun `publishes OrderCreatedEvent for the order only once it is saved`() {
        orderApplicationService.createOrder(validOrder())

        val event = argumentCaptor<OrderCreatedEvent>()
        verify(orderCreatedPublisher).publish(event.capture())
        assertThat(event.firstValue.order.id.value).isEqualTo(savedOrders.single().id)
        assertThat(savedWhenPublished.single()).containsExactlyElementsOf(savedOrders)
    }

    // The pricing rules themselves are tested in order-domain-core (OrderDomainServiceImplTest).
    // This one case checks the wiring around them: the command's item prices reach the Order,
    // the restaurant passed to the domain is the one loaded from the repository, and a rejection
    // stops both the save and the publish.
    @Test
    fun `rejects order when an item price differs from the restaurant's`() {
        assertOrderRejected(order {
            item(burger, quantity = 1, price = "60.00") // the restaurant sells it at 50.00
            item(pizza, quantity = 3)
        })
    }

    @Test
    fun `rejects order when customer does not exist`() {
        assertOrderRejected(validOrder { customerId = UUID.randomUUID() })
    }

    @Test
    fun `rejects order when restaurant does not exist`() {
        assertOrderRejected(validOrder { restaurantId = UUID.randomUUID() })
    }

    @Test
    fun `stores the preferences interpreted from the order notes`() {
        val notes = "no onions, extra spicy, leave at the door"
        val preferences = orderPreferences()
        whenever(orderNoteInterpreter.interpret(notes)).thenReturn(preferences)

        orderApplicationService.createOrder(validOrder { orderNotes = notes })

        assertThat(savedOrders.single().preferences).isEqualTo(preferences)
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = ["", "   "])
    fun `does not call the interpreter when there are no order notes`(notes: String?) {
        orderApplicationService.createOrder(validOrder { orderNotes = notes })

        // The interpreter is an outside service that costs time and money: not calling it is part of the contract.
        verifyNoInteractions(orderNoteInterpreter)
        assertThat(savedOrders.single().preferences).isNull()
    }

    @Test
    fun `still creates the order when the notes cannot be interpreted`() {
        whenever(orderNoteInterpreter.interpret(any())).thenThrow(RuntimeException("interpreter unavailable"))

        val response = orderApplicationService.createOrder(validOrder { orderNotes = "no onions" })

        assertThat(response.orderStatus).isEqualTo(OrderStatus.PENDING)
        assertThat(savedOrders.single().preferences).isNull()
        verify(orderCreatedPublisher).publish(any())
    }

    /** An order from the known customer to the known restaurant, with the items given in [block]. */
    private fun order(block: CreateOrderCommandBuilder.() -> Unit): CreateOrderCommand = createOrderCommand {
        customerId = customer.id.value
        restaurantId = restaurant.id.value
        block()
    }

    /** A valid order of 1 burger and 3 pizzas; [overrides] can change the customer, restaurant or notes. */
    private fun validOrder(overrides: CreateOrderCommandBuilder.() -> Unit = {}): CreateOrderCommand = order {
        item(burger, quantity = 1)
        item(pizza, quantity = 3)
        overrides()
    }

    private fun assertOrderRejected(command: CreateOrderCommand) {
        assertThatExceptionOfType(OrderDomainException::class.java)
            .isThrownBy { orderApplicationService.createOrder(command) }
        assertThat(savedOrders).isEmpty()
        verifyNoInteractions(orderCreatedPublisher)
    }

    /** What a real repository would have stored: the order's state copied at the moment of the save. */
    private data class SavedOrder(
        val id: UUID,
        val trackingID: UUID,
        val customerID: CustomerID,
        val restaurantID: RestaurantID,
        val status: OrderStatus,
        val preferences: OrderPreferences?,
    ) {
        companion object {
            fun of(order: Order) = SavedOrder(
                id = order.id.value,
                trackingID = order.trackingID.value,
                customerID = order.customerID,
                restaurantID = order.restaurantID,
                status = order.orderStatus,
                preferences = order.orderPreferences,
            )
        }
    }
}
