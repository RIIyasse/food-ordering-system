package com.ilyasse.foodordering.order.adapter.persistence.restaurant.entity

import com.ilyasse.foodordering.order.adapter.persistence.BaseEntity
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.IdClass
import jakarta.persistence.Table
import org.hibernate.annotations.Immutable
import java.math.BigDecimal
import java.util.UUID

/**
 * One product of one restaurant, read from the restaurant service's materialized view. The order service only
 * reads restaurant data, so the entity is @Immutable: Hibernate never writes it.
 *
 * Temporary: it reads the restaurant schema of the shared database. Once each service has its own database, the
 * order service will keep its own copy of this data (filled from restaurant events) instead.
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
