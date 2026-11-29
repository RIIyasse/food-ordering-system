package com.ilyasse.foodordering.common.domain.ddd.event

import com.ilyasse.foodordering.common.domain.ddd.Identifier
import java.util.UUID
import kotlin.time.Instant

/**
 * Event emitted by any domain fact
 */
interface DomainEvent<out ID : Identifier<*>> : Event {
    val aggregateId: ID
    val eventId: UUID
    val occuredAt: Instant
}