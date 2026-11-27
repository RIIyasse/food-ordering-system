package com.ilyasse.foodordering.order.application.ports.output.publisher.payment

import com.ilyasse.foodordering.common.domain.ddd.event.publisher.DomainEventPublisher
import com.ilyasse.foodordering.order.domain.event.OrderCreatedEvent

interface OrderCreatedPaymentRequestMessagePublisher : DomainEventPublisher<OrderCreatedEvent> {
}