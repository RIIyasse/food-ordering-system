package com.ilyasse.foodordering.restaurant.adapter.persistence.saga.order.mapper

import com.ilyasse.foodordering.restaurant.adapter.persistence.saga.order.entity.OrderSagaEntity
import com.ilyasse.foodordering.restaurant.application.saga.OrderSaga
import org.springframework.stereotype.Component
import kotlin.time.toJavaInstant
import kotlin.time.toKotlinInstant

@Component
class OrderSagaDataAccessMapper {

    fun toEntity(orderSaga: OrderSaga): OrderSagaEntity = OrderSagaEntity(
        id = orderSaga.id,
        sagaId = orderSaga.sagaId,
        type = orderSaga.type,
        approvalStatus = orderSaga.approvalStatus,
        payload = orderSaga.response,
        createdAt = orderSaga.createdAt.toJavaInstant(),
        version = orderSaga.version,
    )

    fun toOrderSaga(entity: OrderSagaEntity): OrderSaga = OrderSaga(
        id = entity.id,
        sagaId = entity.sagaId,
        type = entity.type,
        approvalStatus = entity.approvalStatus,
        response = entity.payload,
        createdAt = entity.createdAt.toKotlinInstant(),
        version = entity.version,
    )
}
