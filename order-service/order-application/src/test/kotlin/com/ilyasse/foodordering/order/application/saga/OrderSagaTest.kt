package com.ilyasse.foodordering.order.application.saga

import com.ilyasse.foodordering.common.domain.valueobject.CustomerId
import com.ilyasse.foodordering.common.domain.valueobject.Money
import com.ilyasse.foodordering.common.domain.valueobject.OrderApprovalStatus
import com.ilyasse.foodordering.common.domain.valueobject.OrderId
import com.ilyasse.foodordering.common.domain.valueobject.OrderStatus
import com.ilyasse.foodordering.common.domain.valueobject.PaymentStatus
import com.ilyasse.foodordering.common.domain.valueobject.RestaurantId
import com.ilyasse.foodordering.order.application.outbox.OutboxPayloadSerializer
import com.ilyasse.foodordering.order.application.outbox.payment.PaymentOutbox
import com.ilyasse.foodordering.order.application.outbox.payment.PaymentOutboxMessage
import com.ilyasse.foodordering.order.application.outbox.payment.PaymentRequestPayload
import com.ilyasse.foodordering.order.application.outbox.restaurantapproval.RestaurantApprovalOutbox
import com.ilyasse.foodordering.order.application.outbox.restaurantapproval.RestaurantApprovalOutboxMessage
import com.ilyasse.foodordering.order.application.outbox.restaurantapproval.RestaurantApprovalRequestPayload
import com.ilyasse.foodordering.order.application.port.output.persistence.OrderRepository
import com.ilyasse.foodordering.order.application.port.output.persistence.PaymentOutboxRepository
import com.ilyasse.foodordering.order.application.port.output.persistence.RestaurantApprovalOutboxRepository
import com.ilyasse.foodordering.order.application.saga.payment.PaymentSagaStep
import com.ilyasse.foodordering.order.application.saga.payment.dto.PaymentResponse
import com.ilyasse.foodordering.order.application.saga.restaurantapproval.RestaurantApprovalSagaStep
import com.ilyasse.foodordering.order.application.saga.restaurantapproval.dto.RestaurantApprovalResponse
import com.ilyasse.foodordering.order.domain.OrderDomainServiceImpl
import com.ilyasse.foodordering.order.domain.entity.Order
import com.ilyasse.foodordering.order.domain.entity.OrderItem
import com.ilyasse.foodordering.order.domain.valueobject.Product
import com.ilyasse.foodordering.order.domain.valueobject.ProductId
import com.ilyasse.foodordering.order.domain.valueobject.TrackingId
import com.ilyasse.foodordering.outbox.OutboxStatus
import com.ilyasse.foodordering.saga.SagaConstants.ORDER_SAGA_NAME
import com.ilyasse.foodordering.saga.SagaStatus
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import tools.jackson.databind.json.JsonMapper
import tools.jackson.module.kotlin.kotlinModule
import tools.jackson.module.kotlin.readValue
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.util.UUID
import kotlin.time.Clock

/**
 * Drives both saga steps, through their use cases, along the scenarios of docs/saga.md and checks the order and the outbox rows after
 * each answer. The repositories are in-memory fakes; the outbox fakes enforce the unique index of the outbox
 * tables on (type, saga_id, saga_status), like PostgreSQL would.
 */
class OrderSagaTest {
    private val objectMapper = JsonMapper.builder().addModule(kotlinModule()).build()
    private val orderRepository = InMemoryOrderRepository()
    private val paymentOutboxTable = InMemoryOutbox<PaymentOutboxMessage>(
        { it.id }, { it.type }, { it.sagaId }, { it.sagaStatus }, { it.copy() },
    )
    private val approvalOutboxTable = InMemoryOutbox<RestaurantApprovalOutboxMessage>(
        { it.id }, { it.type }, { it.sagaId }, { it.sagaStatus }, { it.copy() },
    )
    private val serializer = OutboxPayloadSerializer(objectMapper)
    private val paymentOutbox = PaymentOutbox(paymentOutboxTable.asPaymentRepository(), serializer)
    private val restaurantApprovalOutbox = RestaurantApprovalOutbox(approvalOutboxTable.asRestaurantApprovalRepository(), serializer)

    private val paymentSagaStep =
        PaymentSagaStep(OrderDomainServiceImpl(), orderRepository, paymentOutbox, restaurantApprovalOutbox)
    private val restaurantApprovalSagaStep =
        RestaurantApprovalSagaStep(OrderDomainServiceImpl(), orderRepository, paymentOutbox, restaurantApprovalOutbox)

    private val sagaId = UUID.randomUUID()
    private val order = order()

    @BeforeEach
    fun createOrder() {
        // What CreateOrderTransaction saves: the PENDING order and its payment request.
        orderRepository.save(order)
        paymentOutbox.addRequest(
            PaymentRequestPayload(
                orderId = order.id.value.toString(),
                customerId = order.customerId.value.toString(),
                price = order.price.amount,
                createdAt = ZonedDateTime.now(ZoneOffset.UTC),
                paymentOrderStatus = "PENDING",
            ),
            OrderStatus.PENDING, SagaStatus.STARTED, OutboxStatus.STARTED, sagaId,
        )
        markPaymentRequestSent()
    }

    @Test
    fun `scenario 1 - payment completed then restaurant approved`() {
        paymentSagaStep.paymentCompleted(paymentResponse(PaymentStatus.COMPLETED))

        assertThat(order.orderStatus).isEqualTo(OrderStatus.PAID)
        assertThat(paymentRow().sagaStatus).isEqualTo(SagaStatus.PROCESSING)
        assertThat(paymentRow().processedAt).isNotNull()
        val approvalRequest = approvalRow()
        assertThat(approvalRequest.sagaStatus).isEqualTo(SagaStatus.PROCESSING)
        assertThat(approvalRequest.outboxStatus).isEqualTo(OutboxStatus.STARTED)
        val approvalPayload = objectMapper.readValue<RestaurantApprovalRequestPayload>(approvalRequest.payload)
        assertThat(approvalPayload.orderId).isEqualTo(order.id.value.toString())
        assertThat(approvalPayload.restaurantOrderStatus).isEqualTo("PAID")
        assertThat(approvalPayload.products).hasSize(1)

        restaurantApprovalSagaStep.orderApproved(approvalResponse(OrderApprovalStatus.APPROVED))

        assertThat(order.orderStatus).isEqualTo(OrderStatus.APPROVED)
        assertThat(paymentRow().sagaStatus).isEqualTo(SagaStatus.SUCCEEDED)
        assertThat(approvalRow().sagaStatus).isEqualTo(SagaStatus.SUCCEEDED)
    }

    @Test
    fun `scenario 2 - payment failed`() {
        paymentSagaStep.paymentFailed(paymentResponse(PaymentStatus.FAILED, "not enough credit"))

        assertThat(order.orderStatus).isEqualTo(OrderStatus.CANCELLED)
        assertThat(order.failureMessages).containsExactly("not enough credit")
        assertThat(paymentRow().sagaStatus).isEqualTo(SagaStatus.FAILED)
        assertThat(approvalOutboxTable.rows).isEmpty()
    }

    @Test
    fun `scenario 3 - restaurant rejected then payment refunded`() {
        paymentSagaStep.paymentCompleted(paymentResponse(PaymentStatus.COMPLETED))
        markApprovalRequestSent()

        restaurantApprovalSagaStep.orderRejected(approvalResponse(OrderApprovalStatus.REJECTED, "product unavailable"))

        assertThat(order.orderStatus).isEqualTo(OrderStatus.CANCELLING)
        assertThat(approvalRow().sagaStatus).isEqualTo(SagaStatus.COMPENSATING)
        // The saga's payment row now carries the refund request, waiting to be sent again.
        val refundRequest = paymentRow()
        assertThat(refundRequest.sagaStatus).isEqualTo(SagaStatus.COMPENSATING)
        assertThat(refundRequest.outboxStatus).isEqualTo(OutboxStatus.STARTED)
        assertThat(objectMapper.readValue<PaymentRequestPayload>(refundRequest.payload).paymentOrderStatus)
            .isEqualTo("CANCELLED")

        markPaymentRequestSent()
        paymentSagaStep.paymentRefunded(paymentResponse(PaymentStatus.CANCELLED))

        assertThat(order.orderStatus).isEqualTo(OrderStatus.CANCELLED)
        assertThat(paymentRow().sagaStatus).isEqualTo(SagaStatus.COMPENSATED)
        assertThat(approvalRow().sagaStatus).isEqualTo(SagaStatus.COMPENSATED)
    }

    @Test
    fun `scenario 4 - restaurant rejected then refund failed`() {
        paymentSagaStep.paymentCompleted(paymentResponse(PaymentStatus.COMPLETED))
        restaurantApprovalSagaStep.orderRejected(approvalResponse(OrderApprovalStatus.REJECTED))

        paymentSagaStep.paymentFailed(paymentResponse(PaymentStatus.FAILED, "refund invalid"))

        assertThat(order.orderStatus).isEqualTo(OrderStatus.CANCELLED)
        assertThat(paymentRow().sagaStatus).isEqualTo(SagaStatus.FAILED)
        assertThat(approvalRow().sagaStatus).isEqualTo(SagaStatus.FAILED)
    }

    @Test
    fun `every row ends in a status the outbox cleaners delete`() {
        val deletedByCleaners = listOf(SagaStatus.SUCCEEDED, SagaStatus.FAILED, SagaStatus.COMPENSATED)
        paymentSagaStep.paymentCompleted(paymentResponse(PaymentStatus.COMPLETED))
        restaurantApprovalSagaStep.orderRejected(approvalResponse(OrderApprovalStatus.REJECTED))
        paymentSagaStep.paymentRefunded(paymentResponse(PaymentStatus.CANCELLED))

        assertThat(paymentOutboxTable.rows + approvalOutboxTable.rows).hasSize(2)
        assertThat(paymentOutboxTable.rows.map { it.sagaStatus } + approvalOutboxTable.rows.map { it.sagaStatus })
            .allMatch { it in deletedByCleaners }
    }

    @Test
    fun `ignores a payment response delivered twice`() {
        paymentSagaStep.paymentCompleted(paymentResponse(PaymentStatus.COMPLETED))
        val rowsAfterFirstDelivery = paymentOutboxTable.rows + approvalOutboxTable.rows

        paymentSagaStep.paymentCompleted(paymentResponse(PaymentStatus.COMPLETED)) // would throw: the order is no longer PENDING

        assertThat(order.orderStatus).isEqualTo(OrderStatus.PAID)
        assertThat(paymentOutboxTable.rows + approvalOutboxTable.rows).isEqualTo(rowsAfterFirstDelivery)
    }

    @Test
    fun `ignores an approval response delivered twice`() {
        paymentSagaStep.paymentCompleted(paymentResponse(PaymentStatus.COMPLETED))
        restaurantApprovalSagaStep.orderRejected(approvalResponse(OrderApprovalStatus.REJECTED))
        val rowsAfterFirstDelivery = paymentOutboxTable.rows + approvalOutboxTable.rows

        restaurantApprovalSagaStep.orderRejected(approvalResponse(OrderApprovalStatus.REJECTED))

        assertThat(order.orderStatus).isEqualTo(OrderStatus.CANCELLING)
        assertThat(paymentOutboxTable.rows + approvalOutboxTable.rows).isEqualTo(rowsAfterFirstDelivery)
    }

    private fun paymentRow(): PaymentOutboxMessage = paymentOutboxTable.rows.single()
    private fun approvalRow(): RestaurantApprovalOutboxMessage = approvalOutboxTable.rows.single()

    /** What the outbox relays do once Kafka acknowledged the request. */
    private fun markPaymentRequestSent() =
        paymentOutbox.save(paymentRow().apply { outboxStatus = OutboxStatus.COMPLETED })

    private fun markApprovalRequestSent() =
        restaurantApprovalOutbox.save(approvalRow().apply { outboxStatus = OutboxStatus.COMPLETED })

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
     * Stores copies, like a database: a change to a message is only seen once it is saved.
     * Rejects a second row with the same (type, saga id, saga status), like the unique index of the outbox tables.
     */
    private class InMemoryOutbox<M>(
        private val id: (M) -> UUID,
        private val type: (M) -> String,
        private val sagaId: (M) -> UUID,
        private val sagaStatus: (M) -> SagaStatus,
        private val copy: (M) -> M,
    ) {
        private val stored = linkedMapOf<UUID, M>()
        val rows: List<M> get() = stored.values.map(copy)

        fun save(message: M): M {
            val duplicate = stored.values.any {
                id(it) != id(message) && type(it) == type(message) &&
                    sagaId(it) == sagaId(message) && sagaStatus(it) == sagaStatus(message)
            }
            check(!duplicate) { "unique index (type, saga_id, saga_status) violated for saga ${sagaId(message)}" }
            stored[id(message)] = copy(message)
            return message
        }

        fun find(type: String, sagaId: UUID, statuses: Array<out SagaStatus>): M? =
            stored.values.singleOrNull { type(it) == type && sagaId(it) == sagaId && sagaStatus(it) in statuses }?.let(copy)

        fun asPaymentRepository(): PaymentOutboxRepository = object : PaymentOutboxRepository {
            @Suppress("UNCHECKED_CAST")
            private val outbox = this@InMemoryOutbox as InMemoryOutbox<PaymentOutboxMessage>
            override fun save(paymentOutboxMessage: PaymentOutboxMessage) = outbox.save(paymentOutboxMessage)
            override fun findByTypeAndSagaIdAndSagaStatus(type: String, sagaId: UUID, vararg sagaStatus: SagaStatus) =
                outbox.find(type, sagaId, sagaStatus)
            override fun findByTypeAndOutboxStatusAndSagaStatus(type: String, outboxStatus: OutboxStatus, vararg sagaStatus: SagaStatus) =
                error("not used by the sagas")
            override fun deleteByTypeAndOutboxStatusAndSagaStatus(type: String, outboxStatus: OutboxStatus, vararg sagaStatus: SagaStatus) =
                error("not used by the sagas")
            override fun claim(type: String, outboxStatus: OutboxStatus, limit: Int, vararg sagaStatus: SagaStatus) =
                error("not used by the sagas")
        }

        fun asRestaurantApprovalRepository(): RestaurantApprovalOutboxRepository = object : RestaurantApprovalOutboxRepository {
            @Suppress("UNCHECKED_CAST")
            private val outbox = this@InMemoryOutbox as InMemoryOutbox<RestaurantApprovalOutboxMessage>
            override fun save(restaurantApprovalOutboxMessage: RestaurantApprovalOutboxMessage) = outbox.save(restaurantApprovalOutboxMessage)
            override fun findByTypeAndSagaIdAndSagaStatus(type: String, sagaId: UUID, vararg sagaStatus: SagaStatus) =
                outbox.find(type, sagaId, sagaStatus)
            override fun findByTypeAndOutboxStatusAndSagaStatus(type: String, outboxStatus: OutboxStatus, vararg sagaStatus: SagaStatus) =
                error("not used by the sagas")
            override fun deleteByTypeAndOutboxStatusAndSagaStatus(type: String, outboxStatus: OutboxStatus, vararg sagaStatus: SagaStatus) =
                error("not used by the sagas")
            override fun claim(type: String, outboxStatus: OutboxStatus, limit: Int, vararg sagaStatus: SagaStatus) =
                error("not used by the sagas")
        }
    }
}
