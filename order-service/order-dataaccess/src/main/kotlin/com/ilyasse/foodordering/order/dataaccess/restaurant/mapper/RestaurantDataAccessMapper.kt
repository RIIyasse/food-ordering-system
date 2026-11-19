package com.ilyasse.foodordering.order.dataaccess.restaurant.mapper

import com.ilyasse.foodordering.common.domain.valueobject.Money
import com.ilyasse.foodordering.common.domain.valueobject.RestaurantID
import com.ilyasse.foodordering.order.dataaccess.restaurant.entity.ProductEntity
import com.ilyasse.foodordering.order.dataaccess.restaurant.entity.RestaurantEntity
import com.ilyasse.foodordering.order.domain.core.entity.Restaurant
import com.ilyasse.foodordering.order.domain.core.valueobject.Product
import com.ilyasse.foodordering.order.domain.core.valueobject.ProductID
import org.springframework.stereotype.Component
import java.util.UUID

@Component
class RestaurantDataAccessMapper {

    fun restaurantToRestaurantProducts(restaurant: Restaurant): Set<UUID> =
        restaurant.products.map { it.id.value }.toSet()

    /** The restaurant with only the products in [productIds]: the ones of the order being created. */
    fun restaurantEntityToRestaurant(restaurantEntity: RestaurantEntity, productIds: Set<UUID>): Restaurant =
        Restaurant(
            id = RestaurantID(restaurantEntity.id),
            products = restaurantEntity.products
                .filter { it.id in productIds }
                .map(::productEntityToProduct)
                .toMutableList(),
            active = restaurantEntity.active,
        )

    private fun productEntityToProduct(productEntity: ProductEntity) = Product(
        id = ProductID(productEntity.id),
        name = productEntity.name,
        price = Money(productEntity.price),
    )
}
