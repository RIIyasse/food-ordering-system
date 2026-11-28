package com.ilyasse.foodordering.restaurant.bootstrap

import com.ilyasse.foodordering.common.domain.valueobject.OrderApprovalStatus
import com.ilyasse.foodordering.common.domain.valueobject.RestaurantOrderStatus
import com.ilyasse.foodordering.outbox.OutboxStatus
import com.ilyasse.foodordering.restaurant.adapter.persistence.outbox.repository.OrderOutboxJpaRepository
import com.ilyasse.foodordering.restaurant.application.messaging.restaurantapproval.RestaurantApprovalRequestMessageListener
import com.ilyasse.foodordering.restaurant.application.messaging.restaurantapproval.dto.ProductDTO
import com.ilyasse.foodordering.restaurant.application.messaging.restaurantapproval.dto.RestaurantApprovalRequest
import com.ilyasse.foodordering.saga.SagaConstants.ORDER_SAGA_NAME
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.dao.DataAccessException
import java.math.BigDecimal
import java.sql.SQLException
import java.util.UUID
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import kotlin.time.Clock

/**
 * The same approval request delivered twice must be decided once: the second copy is stopped by the unique index
 * of the outbox table, (type, saga_id, approval_status, outbox_status).
 *
 * Needs the PostgreSQL database of infrastructure/docker-compose/postgresql: run with
 * `./gradlew :restaurant-service:restaurant-bootstrap:integrationTest`. Kafka is not needed: the listeners
 * do not start and the outbox scheduler does not run during the test.
 */
@Tag("integration")
@SpringBootTest(
    classes = [RestaurantServiceApplication::class],
    properties = [
        "kafka-consumer-config.auto-startup=false",
        "restaurant-service.outbox-scheduler-initial-delay=3600000",
    ],
)
class RestaurantApprovalRequestMessageListenerIT {

    private val logger = LoggerFactory.getLogger(javaClass)

    @Autowired
    private lateinit var restaurantApprovalRequestMessageListener: RestaurantApprovalRequestMessageListener

    @Autowired
    private lateinit var orderOutboxJpaRepository: OrderOutboxJpaRepository

    @Test
    fun `decides a request delivered twice only once`() {
        val sagaId = UUID.randomUUID()
        restaurantApprovalRequestMessageListener.approveOrder(approvalRequest(sagaId))
        approveOrderExpectingDuplicate(sagaId, "second delivery")

        assertOrderOutbox(sagaId)
    }

    @Test
    fun `decides a request delivered twice at the same time only once`() {
        val sagaId = UUID.randomUUID()
        val executor = Executors.newFixedThreadPool(2)
        try {
            val tasks = (1..2).map { thread -> Callable { approveOrderExpectingDuplicate(sagaId, "thread $thread") } }
            executor.invokeAll(tasks).forEach { it.get() }
        } finally {
            executor.shutdown()
        }

        assertOrderOutbox(sagaId)
    }

    private fun approveOrderExpectingDuplicate(sagaId: UUID, label: String) {
        try {
            restaurantApprovalRequestMessageListener.approveOrder(approvalRequest(sagaId))
        } catch (e: DataAccessException) {
            logger.error("DataAccessException occurred for {} with sql state: {}", label, (e.rootCause as? SQLException)?.sqlState)
        }
    }

    private fun assertOrderOutbox(sagaId: UUID) {
        val outbox = orderOutboxJpaRepository.findByTypeAndSagaIdAndOutboxStatus(ORDER_SAGA_NAME, sagaId, OutboxStatus.STARTED)
        assertThat(outbox).isNotNull
        assertThat(outbox!!.sagaId).isEqualTo(sagaId)
        assertThat(outbox.approvalStatus).isEqualTo(OrderApprovalStatus.APPROVED)
    }

    private fun approvalRequest(sagaId: UUID) = RestaurantApprovalRequest(
        id = UUID.randomUUID(),
        sagaId = sagaId,
        restaurantId = RESTAURANT_ID,
        orderId = UUID.randomUUID(),
        restaurantOrderStatus = RestaurantOrderStatus.PAID,
        products = listOf(ProductDTO(PRODUCT_ID, 2)),
        price = BigDecimal("100.00"),
        createdAt = Clock.System.now(),
    )

    private companion object {
        // restaurant_1 (active) and its product_2 (available, 50.00) in init-data.sql.
        val RESTAURANT_ID: UUID = UUID.fromString("d215b5f8-0249-4dc5-89a3-51fd148cfb45")
        val PRODUCT_ID: UUID = UUID.fromString("d215b5f8-0249-4dc5-89a3-51fd148cfb48")
    }
}
