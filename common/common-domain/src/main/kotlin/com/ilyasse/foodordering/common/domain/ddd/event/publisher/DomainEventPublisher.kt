package com.ilyasse.foodordering.common.domain.ddd.event.publisher

import com.ilyasse.foodordering.common.domain.ddd.event.DomainEvent

interface DomainEventPublisher<T : DomainEvent<*>> {
    fun publish(event: T)
}