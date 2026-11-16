package com.ilyasse.foodordering.common.domain.ddd

import java.util.UUID
import kotlin.time.Instant

/**
 * Event emitted by any domain fact
 */
interface DomainEvent {
    val eventId: UUID
    val occuredAt: Instant
}