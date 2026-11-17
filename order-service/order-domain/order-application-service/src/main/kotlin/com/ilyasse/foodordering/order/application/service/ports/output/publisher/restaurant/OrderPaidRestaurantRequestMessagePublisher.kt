package com.ilyasse.foodordering.order.application.service.ports.output.publisher.restaurant

import com.ilyasse.foodordering.common.domain.ddd.event.publisher.DomainEventPublisher
import com.ilyasse.foodordering.order.domain.core.event.OrderPaidEvent

interface OrderPaidRestaurantRequestMessagePublisher : DomainEventPublisher<OrderPaidEvent> {
}