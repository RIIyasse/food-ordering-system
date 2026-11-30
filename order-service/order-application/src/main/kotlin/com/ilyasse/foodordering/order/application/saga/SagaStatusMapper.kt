package com.ilyasse.foodordering.order.application.saga

import com.ilyasse.foodordering.common.domain.valueobject.OrderStatus
import com.ilyasse.foodordering.saga.SagaStatus


fun OrderStatus.toSagaStatus() : SagaStatus = when(this) {
    OrderStatus.PAID -> SagaStatus.PROCESSING
    OrderStatus.APPROVED -> SagaStatus.SUCCEEDED
    OrderStatus.CANCELLING -> SagaStatus.COMPENSATING
    OrderStatus.CANCELLED -> SagaStatus.COMPENSATED
    else -> SagaStatus.STARTED
}