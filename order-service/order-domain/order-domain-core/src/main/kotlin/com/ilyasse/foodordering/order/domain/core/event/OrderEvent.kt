package com.ilyasse.foodordering.order.domain.core.event

import com.ilyasse.foodordering.common.domain.ddd.event.DomainEvent
import com.ilyasse.foodordering.common.domain.valueobject.OrderID

sealed interface OrderEvent : DomainEvent<OrderID> {
}