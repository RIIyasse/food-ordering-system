package com.ilyasse.foodordering.common.domain.ddd

/**
 * Event emitted by an aggregate
 */
interface AggregateEvent<out ID: Identifier<*>> : DomainEvent {
    val aggregateID: ID
}