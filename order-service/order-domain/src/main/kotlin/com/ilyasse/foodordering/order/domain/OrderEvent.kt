package com.ilyasse.foodordering.order.domain

import com.ilyasse.foodordering.common.domain.ddd.event.DomainEvent
import com.ilyasse.foodordering.common.domain.valueobject.OrderId

sealed interface OrderEvent : DomainEvent<OrderId> {
}