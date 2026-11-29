package com.ilyasse.foodordering.saga

import com.ilyasse.foodordering.common.domain.ddd.event.Event

interface SagaStep<T, S : Event, U : Event> {
    fun process(data: T): S
    fun compensate(data: T): U
}