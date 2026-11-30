package com.ilyasse.foodordering.saga

import com.ilyasse.foodordering.common.domain.ddd.event.Event

interface SagaStep<T> {
    fun process(data: T)
    fun compensate(data: T)
}