package com.ilyasse.foodordering.common.domain.ddd.event

import com.ilyasse.foodordering.common.domain.ddd.Identifier

/**
 * Event emitted by an aggregate
 */
interface AggregateEvent<out ID: Identifier<*>> {
}