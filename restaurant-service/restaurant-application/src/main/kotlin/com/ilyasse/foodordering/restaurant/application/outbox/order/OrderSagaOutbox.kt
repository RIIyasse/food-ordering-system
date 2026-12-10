package com.ilyasse.foodordering.restaurant.application.outbox.order

import com.ilyasse.foodordering.restaurant.application.port.output.messaging.order.RestaurantApprovalResponsePublisher
import com.ilyasse.foodordering.restaurant.application.port.output.persistence.OrderSagaRepository
import com.ilyasse.foodordering.restaurant.application.saga.OrderSaga
import com.ilyasse.foodordering.saga.SagaConstants.ORDER_SAGA_NAME
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.util.UUID
import kotlin.time.toKotlinInstant

/**
 * Where the approval use case keeps its responses to order-service (ADR-0004): each one is kept in order_saga, the saga
 * state, and its message is written to `outbox_event` for Debezium to send. Runs in the caller's transaction.
 */
@Component
class OrderSagaOutbox(
    private val orderSagaRepository: OrderSagaRepository,
    private val restaurantApprovalResponsePublisher: RestaurantApprovalResponsePublisher,
) {

    private val logger = LoggerFactory.getLogger(javaClass)

    /** The response already given to the saga [sagaId], if there is one: a saga is approved or rejected once. */
    @Transactional(readOnly = true)
    fun findResponse(sagaId: UUID): RestaurantApprovalResponsePayload? =
        orderSagaRepository.findByTypeAndSagaId(ORDER_SAGA_NAME, sagaId)?.response

    /**
     * Keeps the new [response] of the saga [sagaId] and sends it once the transaction commits. Fails on order_saga's
     * unique index when a concurrent copy of the request gave the response first.
     */
    @Transactional
    fun add(sagaId: UUID, response: RestaurantApprovalResponsePayload) {
        val orderSaga = orderSagaRepository.save(
            OrderSaga(
                id = UUID.randomUUID(),
                sagaId = sagaId,
                type = ORDER_SAGA_NAME,
                approvalStatus = response.orderApprovalStatus,
                response = response,
                createdAt = response.createdAt.toKotlinInstant(),
            )
        )
        restaurantApprovalResponsePublisher.publish(sagaId, response)
        logger.info("OrderSaga saved with id: {} and approval status: {}", orderSaga.id, orderSaga.approvalStatus)
    }

    /** Sends again a [response] already given (order-service may have missed it): a new event with the same response. */
    @Transactional
    fun resend(sagaId: UUID, response: RestaurantApprovalResponsePayload) =
        restaurantApprovalResponsePublisher.publish(sagaId, response)
}
