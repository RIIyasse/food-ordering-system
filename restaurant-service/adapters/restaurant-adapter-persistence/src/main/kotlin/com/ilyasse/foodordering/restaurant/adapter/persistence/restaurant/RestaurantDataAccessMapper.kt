package com.ilyasse.foodordering.restaurant.adapter.persistence.restaurant

import com.ilyasse.foodordering.common.domain.valueobject.Money
import com.ilyasse.foodordering.common.domain.valueobject.RestaurantId

import com.ilyasse.foodordering.restaurant.domain.OrderDetail
import com.ilyasse.foodordering.restaurant.domain.Product
import com.ilyasse.foodordering.restaurant.domain.Restaurant
import com.ilyasse.foodordering.restaurant.domain.ProductId
import org.springframework.stereotype.Component
import java.util.UUID

@Component
class RestaurantDataAccessMapper {

    fun restaurantToRestaurantProducts(restaurant: Restaurant): Set<UUID> =
        restaurant.orderDetail.products.map { it.id.value }.toSet()

    /**
     * The restaurant as its own data describes it: the rows of one restaurant, one per product found.
     * The restaurant columns are the same on every row, so they are read from the first one. The order detail
     * keeps the requested order's id, status and total, with the catalogue products in place of the ordered ones.
     */
    fun restaurantEntitiesToRestaurant(restaurantEntities: List<RestaurantEntity>, requested: OrderDetail): Restaurant {
        val first = restaurantEntities.first()
        return Restaurant(
            id = RestaurantId(first.restaurantId),
            orderDetail = OrderDetail(
                id = requested.id,
                orderStatus = requested.orderStatus,
                totalAmount = requested.totalAmount,
                products = restaurantEntities.map(::restaurantEntityToProduct),
            ),
            active = first.restaurantActive,
        )
    }

    private fun restaurantEntityToProduct(restaurantEntity: RestaurantEntity) = Product(
        id = ProductId(restaurantEntity.productId),
        name = restaurantEntity.productName,
        price = Money(restaurantEntity.productPrice),
        available = restaurantEntity.productAvailable,
    )
}
