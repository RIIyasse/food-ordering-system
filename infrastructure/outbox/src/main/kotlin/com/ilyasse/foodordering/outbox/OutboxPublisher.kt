package com.ilyasse.foodordering.outbox

import org.springframework.boot.context.properties.bind.Binder
import org.springframework.context.annotation.Condition
import org.springframework.context.annotation.ConditionContext
import org.springframework.context.annotation.Conditional
import org.springframework.core.env.Environment
import org.springframework.core.type.AnnotatedTypeMetadata

/**
 * Who sends a service's events to Kafka (`outbox.publisher`), while the services move from the polling relays to
 * Debezium (ADR-0004). An unknown value stops the service at startup.
 */
enum class OutboxPublisher(val usesRelay: Boolean, val usesCdc: Boolean) {
    /** The default: the events are written to the service's old outbox table, and its relay sends them. */
    RELAY(usesRelay = true, usesCdc = false),

    /**
     * The step between the two: the new events go to `outbox_event`, and the relay still runs, to send the rows waiting
     * in the old table. Move to [CDC] once no row is STARTED: without this step, nothing would send them.
     */
    CDC_DRAIN(usesRelay = true, usesCdc = true),

    /** The events are written to `outbox_event` and Debezium sends them. The relay and the cleaner do not exist. */
    CDC(usesRelay = false, usesCdc = true);

    companion object {
        fun of(environment: Environment): OutboxPublisher =
            Binder.get(environment).bind("outbox.publisher", OutboxPublisher::class.java).orElse(null) ?: RELAY
    }
}

/** The bean exists only when the polling relay runs. */
@Target(AnnotationTarget.CLASS, AnnotationTarget.FUNCTION)
@Conditional(OnOutboxRelay::class)
annotation class ConditionalOnOutboxRelay

/** The bean exists only when the new events go to `outbox_event`, for Debezium. */
@Target(AnnotationTarget.CLASS, AnnotationTarget.FUNCTION)
@Conditional(OnOutboxCdc::class)
annotation class ConditionalOnOutboxCdc

internal class OnOutboxRelay : Condition {
    override fun matches(context: ConditionContext, metadata: AnnotatedTypeMetadata): Boolean =
        OutboxPublisher.of(context.environment).usesRelay
}

internal class OnOutboxCdc : Condition {
    override fun matches(context: ConditionContext, metadata: AnnotatedTypeMetadata): Boolean =
        OutboxPublisher.of(context.environment).usesCdc
}
