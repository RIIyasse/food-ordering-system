package com.ilyasse.foodordering.order.adapter.persistence.restaurant.mapper

import com.ilyasse.foodordering.common.domain.valueobject.Money
import com.ilyasse.foodordering.common.domain.valueobject.RestaurantId
import com.ilyasse.foodordering.order.adapter.persistence.restaurant.entity.RestaurantEntity
import com.ilyasse.foodordering.order.domain.entity.Restaurant
import com.ilyasse.foodordering.order.domain.valueobject.Product
import com.ilyasse.foodordering.order.domain.valueobject.ProductId
import org.springframework.stereotype.Component
import java.util.UUID

@Component
class RestaurantDataAccessMapper {

    fun restaurantToRestaurantProducts(restaurant: Restaurant): Set<UUID> =
        restaurant.products.map { it.id.value }.toSet()

    /**
     * The restaurant with the products of [restaurantEntities]: the rows of one restaurant, one per product.
     * The restaurant columns are the same on every row, so they are read from the first one.
     */
    fun restaurantEntitiesToRestaurant(restaurantEntities: List<RestaurantEntity>): Restaurant {
        val first = restaurantEntities.first()
        return Restaurant(
            id = RestaurantId(first.restaurantId),
            products = restaurantEntities.map(::restaurantEntityToProduct).toMutableList(),
            active = first.restaurantActive,
        )
    }

    private fun restaurantEntityToProduct(restaurantEntity: RestaurantEntity) = Product(
        id = ProductId(restaurantEntity.productId),
        name = restaurantEntity.productName,
        price = Money(restaurantEntity.productPrice),
    )
}
