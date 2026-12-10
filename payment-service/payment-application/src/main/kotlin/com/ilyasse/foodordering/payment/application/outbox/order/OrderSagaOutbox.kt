package com.ilyasse.foodordering.payment.application.outbox.order

import com.ilyasse.foodordering.common.domain.valueobject.PaymentStatus
import com.ilyasse.foodordering.payment.application.port.output.messaging.order.PaymentResponsePublisher
import com.ilyasse.foodordering.payment.application.port.output.persistence.OrderSagaRepository
import com.ilyasse.foodordering.payment.application.saga.OrderSaga
import com.ilyasse.foodordering.saga.SagaConstants.ORDER_SAGA_NAME
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional
import java.util.UUID
import kotlin.time.toKotlinInstant

/**
 * Where the payment use case keeps its responses to order-service (ADR-0004): each one is kept in order_saga, the saga
 * state, and its message is written to `outbox_event` for Debezium to send. Runs in the caller's transaction.
 */
@Component
class OrderSagaOutbox(
    private val orderSagaRepository: OrderSagaRepository,
    private val paymentResponsePublisher: PaymentResponsePublisher,
) {

    private val logger = LoggerFactory.getLogger(javaClass)

    /** The response already given to the request with [paymentStatus] of the saga [sagaId], if there is one. */
    @Transactional(readOnly = true)
    fun findResponse(sagaId: UUID, paymentStatus: PaymentStatus): PaymentResponsePayload? =
        orderSagaRepository.findByTypeAndSagaIdAndPaymentStatus(ORDER_SAGA_NAME, sagaId, paymentStatus)?.response

    /**
     * Keeps the new [response] of the saga [sagaId] and sends it once the transaction commits. Fails on order_saga's
     * unique index when a concurrent copy of the request gave the response first.
     */
    @Transactional
    fun add(sagaId: UUID, response: PaymentResponsePayload) {
        val orderSaga = orderSagaRepository.save(
            OrderSaga(
                id = UUID.randomUUID(),
                sagaId = sagaId,
                type = ORDER_SAGA_NAME,
                paymentStatus = response.paymentStatus,
                response = response,
                createdAt = response.createdAt.toKotlinInstant(),
            )
        )
        paymentResponsePublisher.publish(sagaId, response)
        logger.info("OrderSaga saved with id: {} and payment status: {}", orderSaga.id, orderSaga.paymentStatus)
    }

    /** Sends again a [response] already given (order-service may have missed it): a new event with the same response. */
    @Transactional
    fun resend(sagaId: UUID, response: PaymentResponsePayload) =
        paymentResponsePublisher.publish(sagaId, response)
}
