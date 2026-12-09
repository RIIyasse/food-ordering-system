package com.ilyasse.foodordering.order.adapter.persistence.saga.restaurantapproval.mapper

import com.ilyasse.foodordering.order.application.saga.restaurantapproval.RestaurantApprovalSaga
import com.ilyasse.foodordering.order.adapter.persistence.saga.restaurantapproval.entity.RestaurantApprovalSagaEntity
import org.springframework.stereotype.Component

@Component
class RestaurantApprovalSagaDataAccessMapper {

    fun toEntity(restaurantApprovalSaga: RestaurantApprovalSaga): RestaurantApprovalSagaEntity = RestaurantApprovalSagaEntity(
        id = restaurantApprovalSaga.id,
        sagaId = restaurantApprovalSaga.sagaId,
        type = restaurantApprovalSaga.type,
        sagaStatus = restaurantApprovalSaga.sagaStatus,
        orderStatus = restaurantApprovalSaga.orderStatus,
        createdAt = restaurantApprovalSaga.createdAt,
        version = restaurantApprovalSaga.version,
    )

    fun toRestaurantApprovalSaga(entity: RestaurantApprovalSagaEntity): RestaurantApprovalSaga = RestaurantApprovalSaga(
        id = entity.id,
        sagaId = entity.sagaId,
        type = entity.type,
        sagaStatus = entity.sagaStatus,
        orderStatus = entity.orderStatus,
        createdAt = entity.createdAt,
        version = entity.version,
    )
}
