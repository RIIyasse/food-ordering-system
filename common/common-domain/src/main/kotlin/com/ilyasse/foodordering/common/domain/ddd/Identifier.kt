package com.ilyasse.foodordering.common.domain.ddd

/**
 * Typed identity of an entity or aggregate.
 *
 * Implement it with a value class so ids of different aggregates can never be mixed up
 * and cost nothing at runtime:
 *
 * ```
 * @JvmInline
 * value class OrderId(override val value: UUID) : Identifier<UUID> {
 *     companion object { fun new() = OrderId(UUID.randomUUID()) }
 * }
 * ```
 */
interface Identifier<out T : Any> {
    val value: T
}