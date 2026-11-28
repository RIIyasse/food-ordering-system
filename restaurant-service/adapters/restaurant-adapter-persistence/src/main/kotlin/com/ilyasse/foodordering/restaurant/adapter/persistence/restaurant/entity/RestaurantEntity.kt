package com.ilyasse.foodordering.restaurant.adapter.persistence.restaurant.entity

import com.ilyasse.foodordering.restaurant.adapter.persistence.BaseEntity
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.IdClass
import jakarta.persistence.Table
import org.hibernate.annotations.Immutable
import java.math.BigDecimal
import java.util.UUID

/**
 * One product of one restaurant, read from the order_restaurant_m_view materialized view (refreshed by a trigger
 * when restaurant_products changes). The view is read-only, so the entity is @Immutable: Hibernate never writes it.
 */
@Entity
@Immutable
@Table(name = "order_restaurant_m_view", schema = "restaurant")
@IdClass(RestaurantEntityId::class)
class RestaurantEntity(
    @Id
    var restaurantId: UUID,
    @Id
    var productId: UUID,
    var restaurantName: String,
    var restaurantActive: Boolean,
    var productName: String,
    var productPrice: BigDecimal,
    var productAvailable: Boolean,
) : BaseEntity<RestaurantEntityId>() {

    override fun entityId(): RestaurantEntityId = RestaurantEntityId(restaurantId, productId)
}
