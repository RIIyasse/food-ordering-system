package com.ilyasse.foodordering.restaurant.application.port.output.persistence

import com.ilyasse.foodordering.restaurant.application.saga.OrderSaga
import java.util.UUID

interface OrderSagaRepository {
    /** Fails on the unique index (type, saga_id) when the saga already has its response. */
    fun save(orderSaga: OrderSaga): OrderSaga
    fun findByTypeAndSagaId(type: String, sagaId: UUID): OrderSaga?
}
