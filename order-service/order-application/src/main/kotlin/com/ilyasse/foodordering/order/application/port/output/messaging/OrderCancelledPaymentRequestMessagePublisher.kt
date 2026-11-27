package com.ilyasse.foodordering.order.application.port.output.messaging

import com.ilyasse.foodordering.common.domain.ddd.event.publisher.DomainEventPublisher
import com.ilyasse.foodordering.order.domain.event.OrderCancelledEvent

interface OrderCancelledPaymentRequestMessagePublisher : DomainEventPublisher<OrderCancelledEvent> {
}