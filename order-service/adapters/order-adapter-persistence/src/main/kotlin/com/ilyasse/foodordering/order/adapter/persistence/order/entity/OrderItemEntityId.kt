package com.ilyasse.foodordering.order.adapter.persistence.order.entity

import java.io.Serializable
import java.util.UUID

/**
 * Primary key class of [OrderItemEntity]. JPA requires the same attribute names as the entity's @Id fields,
 * the parent's id type (UUID) for the @ManyToOne part, a no-arg constructor (all parameters have defaults),
 * and equals/hashCode over every key attribute: a data class gives all of that.
 */
data class OrderItemEntityId(
    var id: Long? = null,
    var order: UUID? = null,
) : Serializable
