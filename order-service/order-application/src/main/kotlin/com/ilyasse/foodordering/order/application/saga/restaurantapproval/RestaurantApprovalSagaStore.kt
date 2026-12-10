package com.ilyasse.foodordering.order.application.saga.restaurantapproval

import com.ilyasse.foodordering.common.domain.valueobject.OrderStatus
import com.ilyasse.foodordering.order.application.outbox.restaurantapproval.RestaurantApprovalRequestPayload
import com.ilyasse.foodordering.order.application.port.output.messaging.restaurantapproval.RestaurantApprovalRequestPublisher
import com.ilyasse.foodordering.order.application.port.output.persistence.RestaurantApprovalSagaRepository
import com.ilyasse.foodordering.order.domain.entity.Order
import com.ilyasse.foodordering.saga.SagaConstants.ORDER_SAGA_NAME
import com.ilyasse.foodordering.saga.SagaStatus
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.util.UUID

/**
 * The restaurant approval step of the sagas (ADR-0004): its state is one row of restaurant_approval_saga, and its
 * approval request is an event of `outbox_event`, which Debezium sends once the transaction commits.
 */
@Component
class RestaurantApprovalSagaStore(
    private val restaurantApprovalSagaRepository: RestaurantApprovalSagaRepository,
    private val restaurantApprovalRequestPublisher: RestaurantApprovalRequestPublisher,
) {

    /** The approval step of the saga [sagaId], if it is in one of [sagaStatus]. */
    @Transactional(readOnly = true)
    fun find(sagaId: UUID, vararg sagaStatus: SagaStatus): RestaurantApprovalSaga? =
        restaurantApprovalSagaRepository.findByTypeAndSagaId(ORDER_SAGA_NAME, sagaId)?.takeIf { it.sagaStatus in sagaStatus }

    /**
     * Starts the approval step of the saga [sagaId] with its [request]. Fails on the unique index when a concurrent
     * copy of the payment response started it first.
     */
    @Transactional
    fun start(sagaId: UUID, orderStatus: OrderStatus, sagaStatus: SagaStatus, request: RestaurantApprovalRequestPayload) {
        restaurantApprovalSagaRepository.save(
            RestaurantApprovalSaga(
                id = UUID.randomUUID(),
                sagaId = sagaId,
                type = ORDER_SAGA_NAME,
                sagaStatus = sagaStatus,
                orderStatus = orderStatus,
                createdAt = ZonedDateTime.now(ZoneOffset.UTC),
            )
        )
        restaurantApprovalRequestPublisher.publish(sagaId, request)
    }

    /**
     * Moves [approvalStep] to [sagaStatus] and the order's status. Fails on the version when a concurrent copy of the
     * response moved it first.
     */
    @Transactional
    fun move(approvalStep: RestaurantApprovalSaga, order: Order, sagaStatus: SagaStatus) {
        restaurantApprovalSagaRepository.save(approvalStep.updatedWith(order, sagaStatus))
    }
}
