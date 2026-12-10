package com.ilyasse.foodordering.order.application.saga.payment

import com.ilyasse.foodordering.common.domain.valueobject.OrderStatus
import com.ilyasse.foodordering.order.application.outbox.payment.PaymentRequestPayload
import com.ilyasse.foodordering.order.application.port.output.messaging.payment.PaymentRequestPublisher
import com.ilyasse.foodordering.order.application.port.output.persistence.PaymentSagaRepository
import com.ilyasse.foodordering.order.domain.entity.Order
import com.ilyasse.foodordering.saga.SagaConstants.ORDER_SAGA_NAME
import com.ilyasse.foodordering.saga.SagaStatus
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.util.UUID

/**
 * The payment step of the sagas (ADR-0004): its state is one row of payment_saga, and each payment request (pay or
 * refund) is an event of `outbox_event`, which Debezium sends once the transaction commits.
 */
@Component
class PaymentSagaStore(
    private val paymentSagaRepository: PaymentSagaRepository,
    private val paymentRequestPublisher: PaymentRequestPublisher,
) {

    /** The payment step of the saga [sagaId], if it is in one of [sagaStatus]. */
    @Transactional(readOnly = true)
    fun find(sagaId: UUID, vararg sagaStatus: SagaStatus): PaymentSaga? =
        paymentSagaRepository.findByTypeAndSagaId(ORDER_SAGA_NAME, sagaId)?.takeIf { it.sagaStatus in sagaStatus }

    /** Starts the saga [sagaId] with its payment [request]. */
    @Transactional
    fun start(sagaId: UUID, orderStatus: OrderStatus, request: PaymentRequestPayload) {
        paymentSagaRepository.save(
            PaymentSaga(
                id = UUID.randomUUID(),
                sagaId = sagaId,
                type = ORDER_SAGA_NAME,
                sagaStatus = SagaStatus.STARTED,
                orderStatus = orderStatus,
                createdAt = ZonedDateTime.now(ZoneOffset.UTC),
            )
        )
        paymentRequestPublisher.publish(sagaId, request)
    }

    /**
     * Moves [paymentStep] to [sagaStatus] and the order's status. Fails on the version when a concurrent copy of the
     * response moved it first.
     */
    @Transactional
    fun move(paymentStep: PaymentSaga, order: Order, sagaStatus: SagaStatus) {
        paymentSagaRepository.save(paymentStep.updatedWith(order, sagaStatus))
    }

    /** Moves [paymentStep], and sends a new payment [request]: the refund. */
    @Transactional
    fun moveAndRequest(paymentStep: PaymentSaga, order: Order, sagaStatus: SagaStatus, request: PaymentRequestPayload) {
        move(paymentStep, order, sagaStatus)
        paymentRequestPublisher.publish(paymentStep.sagaId, request)
    }
}
