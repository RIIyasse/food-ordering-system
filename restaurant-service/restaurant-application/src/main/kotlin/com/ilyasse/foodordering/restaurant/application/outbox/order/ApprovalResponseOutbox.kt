package com.ilyasse.foodordering.restaurant.application.outbox.order

import java.util.UUID

/**
 * Where the approval use case keeps its responses to order-service and hands them over for sending, in its own
 * transaction. [OrderOutbox] with the relay (`outbox.publisher: relay`), [OrderSagaOutbox] with Debezium.
 */
interface ApprovalResponseOutbox {

    /** The response already given to the saga [sagaId], if there is one. A saga has one approval step. */
    fun findResponse(sagaId: UUID): RestaurantApprovalResponsePayload?

    /** Keeps the new [response] of the saga [sagaId] and sends it once the transaction commits. */
    fun add(sagaId: UUID, response: RestaurantApprovalResponsePayload)

    /** Sends again a [response] already given: order-service may have missed it. */
    fun resend(sagaId: UUID, response: RestaurantApprovalResponsePayload)
}
