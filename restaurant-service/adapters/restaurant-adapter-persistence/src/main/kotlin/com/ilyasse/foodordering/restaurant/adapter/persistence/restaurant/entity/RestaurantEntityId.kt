package com.ilyasse.foodordering.restaurant.adapter.persistence.restaurant.entity

import java.io.Serializable
import java.util.UUID

/**
 * Composite id of [RestaurantEntity]: a row of the view is one product of one restaurant.
 * The default values give the no-arg constructor JPA needs for an @IdClass (the kotlin-jpa plugin doesn't cover it).
 */
data class RestaurantEntityId(
    var restaurantId: UUID? = null,
    var productId: UUID? = null,
) : Serializable
