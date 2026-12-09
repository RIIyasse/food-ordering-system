package com.ilyasse.foodordering.restaurant.application.outbox.order

import com.ilyasse.foodordering.outbox.ConditionalOnOutboxCdc
import com.ilyasse.foodordering.restaurant.application.port.output.messaging.order.RestaurantApprovalResponseRecorder
import com.ilyasse.foodordering.restaurant.application.port.output.persistence.OrderSagaRepository
import com.ilyasse.foodordering.restaurant.application.saga.OrderSaga
import com.ilyasse.foodordering.saga.SagaConstants.ORDER_SAGA_NAME
import org.slf4j.LoggerFactory
import org.springframework.context.annotation.Primary
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.util.UUID
import kotlin.time.toKotlinInstant

/**
 * The approval responses with Debezium (ADR-0004): each one is kept in order_saga, the saga state, and its message is
 * written to `outbox_event`. @Primary: when it exists, the use case gets it instead of [OrderOutbox].
 */
@Component
@Primary
@ConditionalOnOutboxCdc
class OrderSagaOutbox(
    private val orderSagaRepository: OrderSagaRepository,
    private val orderOutbox: OrderOutbox,
    private val restaurantApprovalResponseRecorder: RestaurantApprovalResponseRecorder,
) : ApprovalResponseOutbox {

    private val logger = LoggerFactory.getLogger(javaClass)

    /**
     * From order_saga, else from order_outbox, whatever its outbox status: a row the previous release or a relay
     * instance wrote is an answer too, even before the relay sends it. Missing it would decide the order twice.
     */
    @Transactional(readOnly = true)
    override fun findResponse(sagaId: UUID): RestaurantApprovalResponsePayload? =
        orderSagaRepository.findByTypeAndSagaId(ORDER_SAGA_NAME, sagaId)?.response
            ?: orderOutbox.findBySagaId(sagaId)?.payload

    /** Fails on order_saga's unique index when a concurrent copy of the request gave the response first. */
    @Transactional
    override fun add(sagaId: UUID, response: RestaurantApprovalResponsePayload) {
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
        restaurantApprovalResponseRecorder.record(sagaId, response)
        logger.info("OrderSaga saved with id: {} and approval status: {}", orderSaga.id, orderSaga.approvalStatus)
    }

    /** A new event with the same response: Debezium sends it after the commit. */
    @Transactional
    override fun resend(sagaId: UUID, response: RestaurantApprovalResponsePayload) =
        restaurantApprovalResponseRecorder.record(sagaId, response)
}
