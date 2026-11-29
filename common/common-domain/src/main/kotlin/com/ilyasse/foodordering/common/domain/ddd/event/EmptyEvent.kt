package com.ilyasse.foodordering.common.domain.ddd.event

/**
 * Returned when an operation produces no event. It has no state, so there is a single instance.
 */
data object EmptyEvent : Event
