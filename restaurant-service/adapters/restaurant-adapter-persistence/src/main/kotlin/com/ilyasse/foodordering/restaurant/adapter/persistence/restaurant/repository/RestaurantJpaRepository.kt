package com.ilyasse.foodordering.restaurant.adapter.persistence.restaurant.repository

import com.ilyasse.foodordering.restaurant.adapter.persistence.restaurant.entity.RestaurantEntity
import com.ilyasse.foodordering.restaurant.adapter.persistence.restaurant.entity.RestaurantEntityId
import org.springframework.data.jpa.repository.JpaRepository
import java.util.UUID

interface RestaurantJpaRepository : JpaRepository<RestaurantEntity, RestaurantEntityId> {

    // The rows of the restaurant for the given products: one row per product found.
    fun findByRestaurantIdAndProductIdIn(restaurantId: UUID, productIds: Collection<UUID>): List<RestaurantEntity>
}
