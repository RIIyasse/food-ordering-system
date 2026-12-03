package com.ilyasse.foodordering.restaurant.bootstrap

import com.ilyasse.foodordering.common.domain.valueobject.OrderApprovalStatus
import com.ilyasse.foodordering.common.domain.valueobject.RestaurantOrderStatus
import com.ilyasse.foodordering.common.test.NoKafka
import com.ilyasse.foodordering.common.test.TwoRelays
import com.ilyasse.foodordering.outbox.OutboxRelayProperties
import com.ilyasse.foodordering.outbox.OutboxStatus
import com.ilyasse.foodordering.restaurant.application.outbox.order.OrderOutbox
import com.ilyasse.foodordering.restaurant.application.outbox.order.OrderOutboxMessage
import com.ilyasse.foodordering.restaurant.application.outbox.order.OrderOutboxRelay
import com.ilyasse.foodordering.restaurant.application.outbox.order.RestaurantApprovalResponsePayload
import com.ilyasse.foodordering.restaurant.application.port.output.messaging.order.RestaurantApprovalResponsePublisher
import com.ilyasse.foodordering.restaurant.application.port.output.persistence.OrderOutboxRepository
import com.ilyasse.foodordering.restaurant.application.port.output.persistence.RestaurantRepository
import com.ilyasse.foodordering.restaurant.application.usecase.restaurantapproval.HandleRestaurantApprovalRequestUseCase
import com.ilyasse.foodordering.restaurant.application.usecase.restaurantapproval.dto.ProductDTO
import com.ilyasse.foodordering.restaurant.application.usecase.restaurantapproval.dto.RestaurantApprovalRequest
import com.ilyasse.foodordering.restaurant.domain.exception.RestaurantNotFoundException
import com.ilyasse.foodordering.saga.SagaConstants.ORDER_SAGA_NAME
import java.math.BigDecimal
import java.sql.SQLException
import java.util.UUID
import java.util.concurrent.CyclicBarrier
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit.SECONDS
import kotlin.time.Clock
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.assertj.core.api.Assertions.catchThrowable
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.never
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.dao.DataAccessException
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.jdbc.core.simple.JdbcClient
import org.springframework.test.context.DynamicPropertyRegistry
import org.springframework.test.context.DynamicPropertySource
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean
import org.testcontainers.junit.jupiter.Container
import org.testcontainers.junit.jupiter.Testcontainers
import org.testcontainers.postgresql.PostgreSQLContainer

/**
 * The approval requests on a real PostgreSQL, against the restaurants and products of the seed data (R__seed_data.sql): a request
 * must be decided at most once, however often Kafka delivers it.
 *
 * The guard against duplicates is the unique index of the outbox table, (type, saga_id, approval_status,
 * outbox_status): a second copy of a request fails on it with a unique violation (SQL state 23505), which the Kafka
 * listener logs and skips (see logDuplicateOrRethrow), and its whole transaction is rolled back.
 *
 * Kafka is not involved: the listeners do not start, the outbox relay does not run, the tests call the use case and
 * the response publisher is a mock.
 */
@SpringBootTest(
    properties = [
        NoKafka.BOOTSTRAP_SERVERS,
        NoKafka.SCHEMA_REGISTRY_URL,
        "kafka-consumer-config.auto-startup=false",
        "restaurant-service.outbox-scheduler-initial-delay=3600000",
        "spring.jpa.show-sql=false",
        // The restaurants and products these tests order from are the seed data (same locations as the dev profile).
        "spring.flyway.locations=classpath:db/migration,classpath:db/seed-data",
    ]
)
@Testcontainers(disabledWithoutDocker = true)
@DisplayName("Restaurant approval requests")
class RestaurantApprovalRequestConcurrencyIT {

    @Autowired
    private lateinit var handleRestaurantApprovalRequestUseCase: HandleRestaurantApprovalRequestUseCase

    @Autowired
    private lateinit var orderOutboxRepository: OrderOutboxRepository

    @Autowired
    private lateinit var orderOutboxRelay: OrderOutboxRelay

    @Autowired
    private lateinit var orderOutbox: OrderOutbox

    @Autowired
    private lateinit var outboxRelayProperties: OutboxRelayProperties

    @Autowired
    private lateinit var jdbcClient: JdbcClient

    // A spy, so the race tests can hold both transactions right after their "already answered?" check.
    @MockitoSpyBean
    private lateinit var restaurantRepository: RestaurantRepository

    // Stands in for the Kafka publisher, so the tests can see the responses sent again.
    @MockitoBean
    private lateinit var restaurantApprovalResponsePublisher: RestaurantApprovalResponsePublisher

    // A new saga and order for each test: the rows of one test never match another one's.
    private val sagaId = UUID.randomUUID()
    private val orderId = UUID.randomUUID()

    @Nested
    @DisplayName("Approving an order")
    inner class ApproveOrder {

        @Test
        fun `approves an order whose products are available and whose total is right`() {
            handleRestaurantApprovalRequestUseCase.approveOrder(approvalRequest())

            assertDecidedOnce(OrderApprovalStatus.APPROVED)
            assertThat(response(OrderApprovalStatus.APPROVED).payload.failureMessages).isEmpty()
        }

        @Test
        fun `rejects an order with a product that is not available`() {
            handleRestaurantApprovalRequestUseCase.approveOrder(
                approvalRequest(ProductDTO(UNAVAILABLE_PRODUCT_ID, 1), price = "25.00"),
            )

            assertDecidedOnce(OrderApprovalStatus.REJECTED)
            assertThat(response(OrderApprovalStatus.REJECTED).payload.failureMessages)
                .containsExactly("Product with id: $UNAVAILABLE_PRODUCT_ID is not available")
        }

        @Test
        fun `rejects an order whose total does not match the restaurant's prices`() {
            handleRestaurantApprovalRequestUseCase.approveOrder(approvalRequest(price = "90.00"))

            assertDecidedOnce(OrderApprovalStatus.REJECTED)
            assertThat(response(OrderApprovalStatus.REJECTED).payload.failureMessages)
                .containsExactly("Price total is not correct for order: $orderId")
        }

        @Test
        fun `rejects an order with a product the restaurant does not sell`() {
            // product_4 belongs to restaurant_2: restaurant_1 has no price for it.
            handleRestaurantApprovalRequestUseCase.approveOrder(
                approvalRequest(ProductDTO(AVAILABLE_PRODUCT_ID, 2), ProductDTO(OTHER_RESTAURANT_PRODUCT_ID, 1), price = "140.00"),
            )

            assertDecidedOnce(OrderApprovalStatus.REJECTED)
            assertThat(response(OrderApprovalStatus.REJECTED).payload.failureMessages)
                .contains("Product with id: $OTHER_RESTAURANT_PRODUCT_ID is not available")
        }

        @Test
        fun `rejects an order of a restaurant that is not active`() {
            handleRestaurantApprovalRequestUseCase.approveOrder(
                approvalRequest(ProductDTO(OTHER_RESTAURANT_PRODUCT_ID, 1), price = "40.00")
                    .copy(restaurantId = INACTIVE_RESTAURANT_ID),
            )

            assertDecidedOnce(OrderApprovalStatus.REJECTED)
            assertThat(response(OrderApprovalStatus.REJECTED).payload.failureMessages)
                .containsExactly("Restaurant with id: $INACTIVE_RESTAURANT_ID is not active")
        }

        @Test
        fun `is rejected and changes nothing for an unknown restaurant`() {
            val request = approvalRequest().copy(restaurantId = UUID.randomUUID())

            assertThatThrownBy { handleRestaurantApprovalRequestUseCase.approveOrder(request) }
                .isInstanceOf(RestaurantNotFoundException::class.java)

            assertThat(approvalStatuses()).isEmpty()
            assertThat(outboxRows()).isEmpty()
            verify(restaurantApprovalResponsePublisher, never()).publish(any())
        }
    }

    /** Kafka delivers at least once: the same request may come again, even while the first copy is running. */
    @Nested
    @DisplayName("A request delivered twice")
    inner class DuplicateDelivery {

        @Test
        fun `decides the order once`() {
            handleRestaurantApprovalRequestUseCase.approveOrder(approvalRequest())

            // The response is still in the outbox (STARTED): the second copy fails on the unique index.
            val failure = catchThrowable { handleRestaurantApprovalRequestUseCase.approveOrder(approvalRequest()) }

            assertIsDuplicate(failure)
            assertDecidedOnce(OrderApprovalStatus.APPROVED)
        }

        @Test
        fun `decides the order once when both copies run at the same time`() {
            holdBothTransactionsAfterTheirCheck()

            val failures = handleTwiceConcurrently { handleRestaurantApprovalRequestUseCase.approveOrder(approvalRequest()) }

            assertThat(failures).hasSize(1)
            assertIsDuplicate(failures.single())
            assertDecidedOnce(OrderApprovalStatus.APPROVED)
        }

        @Test
        fun `resends the response without deciding again once the response was sent`() {
            handleRestaurantApprovalRequestUseCase.approveOrder(approvalRequest())
            markResponseSent()

            handleRestaurantApprovalRequestUseCase.approveOrder(approvalRequest())

            // The response already sent goes out again: order-service may have missed it.
            val resent = argumentCaptor<OrderOutboxMessage>()
            verify(restaurantApprovalResponsePublisher, times(1)).publish(resent.capture())
            assertThat(resent.firstValue.sagaId).isEqualTo(sagaId)
            assertThat(resent.firstValue.payload.orderId).isEqualTo(orderId)
            assertThat(resent.firstValue.approvalStatus).isEqualTo(OrderApprovalStatus.APPROVED)

            assertThat(approvalStatuses()).containsExactly(OrderApprovalStatus.APPROVED)
            assertThat(outboxRows()).containsExactly(OrderApprovalStatus.APPROVED to OutboxStatus.COMPLETED)
        }
    }

    /**
     * The use case reads the restaurant's data right after checking whether the request was already answered.
     * Making both transactions wait for each other there means both have passed that check before either one writes.
     */
    private fun holdBothTransactionsAfterTheirCheck() {
        val barrier = CyclicBarrier(2)
        doAnswer { invocation ->
            barrier.await(10, SECONDS)
            invocation.callRealMethod()
        }.whenever(restaurantRepository).findRestaurantInformation(any())
    }

    /** Runs [handle] on two threads at once and returns what the failing calls threw. */
    private fun handleTwiceConcurrently(handle: () -> Unit): List<Throwable> {
        val executor = Executors.newFixedThreadPool(2)
        try {
            return List(2) { executor.submit<Throwable?> { runCatching(handle).exceptionOrNull() } }
                .mapNotNull { it.get(30, SECONDS) }
        } finally {
            executor.shutdownNow()
        }
    }

    /** What the relay does once Kafka acknowledged the response. */
    private fun markResponseSent() {
        val row = orderOutboxRepository.findByTypeAndSagaIdAndOutboxStatus(ORDER_SAGA_NAME, sagaId, OutboxStatus.STARTED)!!
        orderOutboxRelay.updateOutboxStatus(row, OutboxStatus.COMPLETED)
    }

    /** The failure the Kafka listener recognises as a duplicate and skips. */
    private fun assertIsDuplicate(failure: Throwable?) {
        assertThat(failure).isInstanceOf(DataIntegrityViolationException::class.java)
        assertThat(((failure as DataAccessException).rootCause as? SQLException)?.sqlState)
            .isEqualTo(UNIQUE_VIOLATION_SQL_STATE)
    }

    private fun assertDecidedOnce(status: OrderApprovalStatus) {
        assertThat(approvalStatuses()).containsExactly(status)
        assertThat(outboxRows()).containsExactly(status to OutboxStatus.STARTED)
    }

    private fun response(status: OrderApprovalStatus): OrderOutboxMessage =
        orderOutboxRepository.findByTypeAndSagaIdAndOutboxStatus(ORDER_SAGA_NAME, sagaId, OutboxStatus.STARTED)!!
            .also { assertThat(it.approvalStatus).isEqualTo(status) }

    private fun approvalStatuses(): List<OrderApprovalStatus> =
        jdbcClient.sql("SELECT status FROM restaurant.order_approval WHERE order_id = ?")
            .param(orderId)
            .query { row, _ -> OrderApprovalStatus.valueOf(row.getString("status")) }
            .list()

    private fun outboxRows(): List<Pair<OrderApprovalStatus, OutboxStatus>> =
        jdbcClient.sql("SELECT approval_status, outbox_status FROM restaurant.order_outbox WHERE saga_id = ?")
            .param(sagaId)
            .query { row, _ ->
                OrderApprovalStatus.valueOf(row.getString("approval_status")) to
                    OutboxStatus.valueOf(row.getString("outbox_status"))
            }
            .list()

    /** By default 2 x product_2 (50.00) of restaurant_1: a total of 100.00. */
    private fun approvalRequest(
        vararg products: ProductDTO = arrayOf(ProductDTO(AVAILABLE_PRODUCT_ID, 2)),
        price: String = "100.00",
    ) = RestaurantApprovalRequest(
        id = UUID.randomUUID(),
        sagaId = sagaId,
        restaurantId = RESTAURANT_ID,
        orderId = orderId,
        restaurantOrderStatus = RestaurantOrderStatus.PAID,
        products = products.toList(),
        price = BigDecimal(price),
        createdAt = Clock.System.now(),
    )

    @Nested
    @DisplayName("Two instances' outbox relays")
    inner class TwoInstances {

        /**
         * Two instances run the relay at the same time on its waiting rows, twice a batch: each relay takes a
         * batch of its own, and every row is sent once and marked COMPLETED (see TwoRelays).
         */
        @Test
        fun `send each response once`() {
            // The rows the other tests left waiting would take part of the batches.
            jdbcClient.sql("DELETE FROM restaurant.order_outbox WHERE outbox_status = 'STARTED'").update()
            val sagaIds = List(2 * outboxRelayProperties.batchSize) { UUID.randomUUID().also(::addWaitingResponse) }
            val twoRelays = TwoRelays()
            whenever(restaurantApprovalResponsePublisher.publish(any())).thenAnswer {
                twoRelays.publish((it.arguments[0] as OrderOutboxMessage).sagaId)
            }

            twoRelays.run { orderOutboxRelay.processOutboxMessage() }

            assertThat(twoRelays.sentIds()).containsExactlyInAnyOrderElementsOf(sagaIds)
            assertThat(twoRelays.sentPerRelay()).containsExactly(outboxRelayProperties.batchSize, outboxRelayProperties.batchSize)
            assertThat(outboxStatuses(sagaIds)).hasSize(sagaIds.size).containsOnly(OutboxStatus.COMPLETED)
        }

        private fun addWaitingResponse(sagaId: UUID) = orderOutbox.addResponse(
            RestaurantApprovalResponsePayload(
                orderId = UUID.randomUUID(),
                restaurantId = UUID.randomUUID(),
                createdAt = java.time.Instant.now(),
                orderApprovalStatus = OrderApprovalStatus.APPROVED,
            ),
            OrderApprovalStatus.APPROVED, OutboxStatus.STARTED, sagaId,
        )

        private fun outboxStatuses(sagaIds: List<UUID>): List<OutboxStatus> =
            jdbcClient.sql("SELECT saga_id, outbox_status FROM restaurant.order_outbox")
                .query { row, _ -> row.getObject("saga_id", UUID::class.java) to OutboxStatus.valueOf(row.getString("outbox_status")) }
                .list()
                .filter { it.first in sagaIds }
                .map { it.second }
    }

    companion object {
        private const val UNIQUE_VIOLATION_SQL_STATE = "23505"

        // From the seed data (db/seed-data/R__seed_data.sql). restaurant_1 (active) sells product_1 (25.00, not available) and product_2 (50.00);
        // restaurant_2 (not active) sells product_3 and product_4 (40.00, available).
        private val RESTAURANT_ID: UUID = UUID.fromString("d215b5f8-0249-4dc5-89a3-51fd148cfb45")
        private val INACTIVE_RESTAURANT_ID: UUID = UUID.fromString("d215b5f8-0249-4dc5-89a3-51fd148cfb46")
        private val UNAVAILABLE_PRODUCT_ID: UUID = UUID.fromString("d215b5f8-0249-4dc5-89a3-51fd148cfb47")
        private val AVAILABLE_PRODUCT_ID: UUID = UUID.fromString("d215b5f8-0249-4dc5-89a3-51fd148cfb48")
        private val OTHER_RESTAURANT_PRODUCT_ID: UUID = UUID.fromString("d215b5f8-0249-4dc5-89a3-51fd148cfb50")

        @Container
        @JvmStatic
        val postgres: PostgreSQLContainer = PostgreSQLContainer("postgres:18-alpine")
            // Same connection settings as application.yml: the restaurant schema, and the enum columns bound as text.
            .withUrlParam("currentSchema", "restaurant")
            .withUrlParam("stringtype", "unspecified")

        @DynamicPropertySource
        @JvmStatic
        fun datasource(registry: DynamicPropertyRegistry) {
            registry.add("spring.datasource.url", postgres::getJdbcUrl)
            registry.add("spring.datasource.username", postgres::getUsername)
            registry.add("spring.datasource.password", postgres::getPassword)
        }
    }
}
