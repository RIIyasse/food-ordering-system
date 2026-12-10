package com.ilyasse.foodordering.order.application.saga

import com.ilyasse.foodordering.common.domain.valueobject.CustomerId
import com.ilyasse.foodordering.common.domain.valueobject.Money
import com.ilyasse.foodordering.common.domain.valueobject.OrderApprovalStatus
import com.ilyasse.foodordering.common.domain.valueobject.OrderId
import com.ilyasse.foodordering.common.domain.valueobject.OrderStatus
import com.ilyasse.foodordering.common.domain.valueobject.PaymentStatus
import com.ilyasse.foodordering.common.domain.valueobject.RestaurantId
import com.ilyasse.foodordering.order.application.outbox.payment.PaymentRequestPayload
import com.ilyasse.foodordering.order.application.outbox.restaurantapproval.RestaurantApprovalRequestPayload
import com.ilyasse.foodordering.order.application.port.output.messaging.payment.PaymentRequestPublisher
import com.ilyasse.foodordering.order.application.port.output.messaging.restaurantapproval.RestaurantApprovalRequestPublisher
import com.ilyasse.foodordering.order.application.port.output.persistence.OrderRepository
import com.ilyasse.foodordering.order.application.port.output.persistence.PaymentSagaRepository
import com.ilyasse.foodordering.order.application.port.output.persistence.RestaurantApprovalSagaRepository
import com.ilyasse.foodordering.order.application.saga.payment.PaymentSaga
import com.ilyasse.foodordering.order.application.saga.payment.PaymentSagaStep
import com.ilyasse.foodordering.order.application.saga.payment.PaymentSagaStore
import com.ilyasse.foodordering.order.application.saga.payment.dto.PaymentResponse
import com.ilyasse.foodordering.order.application.saga.restaurantapproval.RestaurantApprovalSaga
import com.ilyasse.foodordering.order.application.saga.restaurantapproval.RestaurantApprovalSagaStep
import com.ilyasse.foodordering.order.application.saga.restaurantapproval.RestaurantApprovalSagaStore
import com.ilyasse.foodordering.order.application.saga.restaurantapproval.dto.RestaurantApprovalResponse
import com.ilyasse.foodordering.order.domain.OrderDomainServiceImpl
import com.ilyasse.foodordering.order.domain.entity.Order
import com.ilyasse.foodordering.order.domain.entity.OrderItem
import com.ilyasse.foodordering.order.domain.valueobject.Product
import com.ilyasse.foodordering.order.domain.valueobject.ProductId
import com.ilyasse.foodordering.order.domain.valueobject.TrackingId
import com.ilyasse.foodordering.saga.SagaStatus
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.util.UUID
import kotlin.time.Clock

/**
 * Drives both saga steps, through their use cases, along the scenarios of docs/saga.md and checks the order, the saga
 * rows and the requests after each answer. The repositories are in-memory fakes that enforce the unique index of the
 * saga tables on (type, saga_id) and their version, like PostgreSQL would; the recorders keep the events written to
 * `outbox_event`.
 */
class OrderSagaTest {
    private val orderRepository = InMemoryOrderRepository()
    private val paymentSagaTable = InMemorySagaTable<PaymentSaga>({ it.id }, { it.type }, { it.sagaId }, { it.version }) { it.copy(version = it.version + 1) }
    private val approvalSagaTable = InMemorySagaTable<RestaurantApprovalSaga>({ it.id }, { it.type }, { it.sagaId }, { it.version }) { it.copy(version = it.version + 1) }
    private val paymentEvents = mutableListOf<Pair<UUID, PaymentRequestPayload>>()
    private val approvalEvents = mutableListOf<Pair<UUID, RestaurantApprovalRequestPayload>>()

    private val paymentSagaStore = PaymentSagaStore(
        paymentSagaTable.asPaymentRepository(),
        object : PaymentRequestPublisher {
            override fun publish(sagaId: UUID, request: PaymentRequestPayload) { paymentEvents += sagaId to request }
        },
    )
    private val approvalSagaStore = RestaurantApprovalSagaStore(
        approvalSagaTable.asApprovalRepository(),
        object : RestaurantApprovalRequestPublisher {
            override fun publish(sagaId: UUID, request: RestaurantApprovalRequestPayload) { approvalEvents += sagaId to request }
        },
    )
    private val paymentSagaStep = PaymentSagaStep(OrderDomainServiceImpl(), orderRepository, paymentSagaStore, approvalSagaStore)
    private val restaurantApprovalSagaStep =
        RestaurantApprovalSagaStep(OrderDomainServiceImpl(), orderRepository, paymentSagaStore, approvalSagaStore)

    private val sagaId = UUID.randomUUID()
    private val order = order()

    @BeforeEach
    fun createOrder() {
        // What CreateOrderTransaction saves: the PENDING order, its saga and its payment request.
        orderRepository.save(order)
        paymentSagaStore.start(sagaId, OrderStatus.PENDING, paymentRequest())
    }

    @Test
    fun `starting the saga writes its payment request`() {
        assertThat(paymentSaga().sagaStatus).isEqualTo(SagaStatus.STARTED)
        assertThat(paymentSaga().orderStatus).isEqualTo(OrderStatus.PENDING)
        assertThat(paymentEvents.single().first).isEqualTo(sagaId)
        assertThat(paymentEvents.single().second.paymentOrderStatus).isEqualTo("PENDING")
    }

    @Test
    fun `scenario 1 - payment completed then restaurant approved`() {
        paymentSagaStep.paymentCompleted(paymentResponse(PaymentStatus.COMPLETED))

        assertThat(order.orderStatus).isEqualTo(OrderStatus.PAID)
        assertThat(paymentSaga().sagaStatus).isEqualTo(SagaStatus.PROCESSING)
        assertThat(approvalSaga().sagaStatus).isEqualTo(SagaStatus.PROCESSING)
        val (approvalSagaId, approvalRequest) = approvalEvents.single()
        assertThat(approvalSagaId).isEqualTo(sagaId)
        assertThat(approvalRequest.orderId).isEqualTo(order.id.value.toString())
        assertThat(approvalRequest.restaurantOrderStatus).isEqualTo("PAID")
        assertThat(approvalRequest.products).hasSize(1)

        restaurantApprovalSagaStep.orderApproved(approvalResponse(OrderApprovalStatus.APPROVED))

        assertThat(order.orderStatus).isEqualTo(OrderStatus.APPROVED)
        assertThat(paymentSaga().sagaStatus).isEqualTo(SagaStatus.SUCCEEDED)
        assertThat(approvalSaga().sagaStatus).isEqualTo(SagaStatus.SUCCEEDED)
        assertThat(paymentSaga().orderStatus).isEqualTo(OrderStatus.APPROVED)
        assertThat(paymentEvents).hasSize(1)
    }

    @Test
    fun `scenario 2 - payment failed`() {
        paymentSagaStep.paymentFailed(paymentResponse(PaymentStatus.FAILED, "not enough credit"))

        assertThat(order.orderStatus).isEqualTo(OrderStatus.CANCELLED)
        assertThat(order.failureMessages).containsExactly("not enough credit")
        assertThat(paymentSaga().sagaStatus).isEqualTo(SagaStatus.FAILED)
        assertThat(approvalSagaTable.rows).isEmpty()
        assertThat(approvalEvents).isEmpty()
    }

    @Test
    fun `scenario 3 - restaurant rejected, the refund is a new request, then payment refunded`() {
        paymentSagaStep.paymentCompleted(paymentResponse(PaymentStatus.COMPLETED))

        restaurantApprovalSagaStep.orderRejected(approvalResponse(OrderApprovalStatus.REJECTED, "product unavailable"))

        assertThat(order.orderStatus).isEqualTo(OrderStatus.CANCELLING)
        assertThat(paymentSaga().sagaStatus).isEqualTo(SagaStatus.COMPENSATING)
        assertThat(approvalSaga().sagaStatus).isEqualTo(SagaStatus.COMPENSATING)
        assertThat(paymentEvents.map { it.second.paymentOrderStatus }).containsExactly("PENDING", "CANCELLED")
        assertThat(paymentEvents.map { it.first }).containsOnly(sagaId)

        paymentSagaStep.paymentRefunded(paymentResponse(PaymentStatus.CANCELLED))

        assertThat(order.orderStatus).isEqualTo(OrderStatus.CANCELLED)
        assertThat(paymentSaga().sagaStatus).isEqualTo(SagaStatus.COMPENSATED)
        assertThat(approvalSaga().sagaStatus).isEqualTo(SagaStatus.COMPENSATED)
    }

    @Test
    fun `scenario 4 - restaurant rejected then refund failed`() {
        paymentSagaStep.paymentCompleted(paymentResponse(PaymentStatus.COMPLETED))
        restaurantApprovalSagaStep.orderRejected(approvalResponse(OrderApprovalStatus.REJECTED))

        paymentSagaStep.paymentFailed(paymentResponse(PaymentStatus.FAILED, "refund invalid"))

        assertThat(order.orderStatus).isEqualTo(OrderStatus.CANCELLED)
        assertThat(paymentSaga().sagaStatus).isEqualTo(SagaStatus.FAILED)
        assertThat(approvalSaga().sagaStatus).isEqualTo(SagaStatus.FAILED)
    }

    @Test
    fun `ignores a payment response delivered twice`() {
        paymentSagaStep.paymentCompleted(paymentResponse(PaymentStatus.COMPLETED))
        val rowsAfterFirstDelivery = paymentSagaTable.rows + approvalSagaTable.rows

        paymentSagaStep.paymentCompleted(paymentResponse(PaymentStatus.COMPLETED)) // would throw: the order is no longer PENDING

        assertThat(order.orderStatus).isEqualTo(OrderStatus.PAID)
        assertThat(paymentSagaTable.rows + approvalSagaTable.rows).isEqualTo(rowsAfterFirstDelivery)
        assertThat(approvalEvents).hasSize(1)
    }

    @Test
    fun `ignores an approval response delivered twice`() {
        paymentSagaStep.paymentCompleted(paymentResponse(PaymentStatus.COMPLETED))
        restaurantApprovalSagaStep.orderRejected(approvalResponse(OrderApprovalStatus.REJECTED))
        val rowsAfterFirstDelivery = paymentSagaTable.rows + approvalSagaTable.rows

        restaurantApprovalSagaStep.orderRejected(approvalResponse(OrderApprovalStatus.REJECTED))

        assertThat(order.orderStatus).isEqualTo(OrderStatus.CANCELLING)
        assertThat(paymentSagaTable.rows + approvalSagaTable.rows).isEqualTo(rowsAfterFirstDelivery)
        assertThat(paymentEvents.map { it.second.paymentOrderStatus }).containsExactly("PENDING", "CANCELLED")
    }

    private fun paymentSaga(): PaymentSaga = paymentSagaTable.rows.single()
    private fun approvalSaga(): RestaurantApprovalSaga = approvalSagaTable.rows.single()

    private fun paymentRequest() = PaymentRequestPayload(
        orderId = order.id.value.toString(),
        customerId = order.customerId.value.toString(),
        price = order.price.amount,
        createdAt = ZonedDateTime.now(ZoneOffset.UTC),
        paymentOrderStatus = "PENDING",
    )

    private fun paymentResponse(status: PaymentStatus, vararg failureMessages: String) = PaymentResponse(
        id = UUID.randomUUID().toString(),
        sagaId = sagaId.toString(),
        orderId = order.id.value.toString(),
        paymentId = UUID.randomUUID().toString(),
        customerId = order.customerId.value.toString(),
        price = order.price.amount,
        createdAt = Clock.System.now(),
        paymentStatus = status,
        failureMessages = failureMessages.toMutableList(),
    )

    private fun approvalResponse(status: OrderApprovalStatus, vararg failureMessages: String) = RestaurantApprovalResponse(
        id = UUID.randomUUID().toString(),
        sagaId = sagaId.toString(),
        orderId = order.id.value.toString(),
        restaurantId = order.restaurantId.value.toString(),
        createdAt = Clock.System.now(),
        orderApprovalStatus = status,
        failureMessages = failureMessages.toMutableList(),
    )

    private fun order() = Order(
        customerId = CustomerId(UUID.randomUUID()),
        restaurantId = RestaurantId(UUID.randomUUID()),
        streetAddress = null,
        price = Money("100.00"),
        orderItems = listOf(
            OrderItem(Product(ProductId(UUID.randomUUID())), quantity = 2, price = Money("50.00"), subTotal = Money("100.00")),
        ),
    )

    /** Keeps the order instance itself, so the test sees the status the saga gave it. */
    private class InMemoryOrderRepository : OrderRepository {
        private val orders = mutableMapOf<OrderId, Order>()
        override fun save(order: Order): Order = order.also { orders[it.id] = it }
        override fun findByTrackingId(trackingId: TrackingId): Order? = orders.values.find { it.trackingId == trackingId }
        override fun findById(id: OrderId): Order? = orders[id]
    }

    /**
     * A saga table: copies, like a database; one row per (type, saga id), like its unique index; and a version that
     * rejects a save made from a stale copy.
     */
    private class InMemorySagaTable<S>(
        private val id: (S) -> UUID,
        private val type: (S) -> String,
        private val sagaId: (S) -> UUID,
        private val version: (S) -> Int,
        private val nextVersion: (S) -> S,
    ) {
        private val stored = linkedMapOf<UUID, S>()
        val rows: List<S> get() = stored.values.toList()

        fun save(saga: S): S {
            check(stored.values.none { id(it) != id(saga) && type(it) == type(saga) && sagaId(it) == sagaId(saga) }) {
                "unique index (type, saga_id) violated for saga ${sagaId(saga)}"
            }
            stored[id(saga)]?.let { check(version(it) == version(saga)) { "stale copy of saga ${sagaId(saga)}" } }
            return nextVersion(saga).also { stored[id(saga)] = it }
        }

        fun find(type: String, sagaId: UUID): S? = stored.values.singleOrNull { type(it) == type && sagaId(it) == sagaId }

        @Suppress("UNCHECKED_CAST")
        fun asPaymentRepository(): PaymentSagaRepository = object : PaymentSagaRepository {
            private val table = this@InMemorySagaTable as InMemorySagaTable<PaymentSaga>
            override fun save(paymentSaga: PaymentSaga) = table.save(paymentSaga)
            override fun findByTypeAndSagaId(type: String, sagaId: UUID) = table.find(type, sagaId)
        }

        @Suppress("UNCHECKED_CAST")
        fun asApprovalRepository(): RestaurantApprovalSagaRepository = object : RestaurantApprovalSagaRepository {
            private val table = this@InMemorySagaTable as InMemorySagaTable<RestaurantApprovalSaga>
            override fun save(restaurantApprovalSaga: RestaurantApprovalSaga) = table.save(restaurantApprovalSaga)
            override fun findByTypeAndSagaId(type: String, sagaId: UUID) = table.find(type, sagaId)
        }
    }
}
