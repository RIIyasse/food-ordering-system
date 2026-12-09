package com.ilyasse.foodordering.order.application.port.output.persistence

import com.ilyasse.foodordering.order.application.saga.restaurantapproval.RestaurantApprovalSaga
import java.util.UUID

interface RestaurantApprovalSagaRepository {
    /** Fails on the unique index (type, saga_id) for a second row of one saga, and on the version for a stale copy. */
    fun save(restaurantApprovalSaga: RestaurantApprovalSaga): RestaurantApprovalSaga
    fun findByTypeAndSagaId(type: String, sagaId: UUID): RestaurantApprovalSaga?
}
