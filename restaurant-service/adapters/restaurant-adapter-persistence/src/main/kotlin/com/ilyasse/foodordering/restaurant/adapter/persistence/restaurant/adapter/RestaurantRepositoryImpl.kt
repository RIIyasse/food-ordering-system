package com.ilyasse.foodordering.restaurant.adapter.persistence.restaurant.adapter

import com.ilyasse.foodordering.restaurant.adapter.persistence.restaurant.mapper.RestaurantDataAccessMapper
import com.ilyasse.foodordering.restaurant.adapter.persistence.restaurant.repository.RestaurantJpaRepository
import com.ilyasse.foodordering.restaurant.application.port.output.persistence.RestaurantRepository
import com.ilyasse.foodordering.restaurant.domain.entity.Restaurant
import org.springframework.stereotype.Component

@Component
class RestaurantRepositoryImpl(
    private val restaurantJpaRepository: RestaurantJpaRepository,
    private val restaurantDataAccessMapper: RestaurantDataAccessMapper,
) : RestaurantRepository {

    override fun findRestaurantInformation(restaurant: Restaurant): Restaurant? {
        val productIds = restaurantDataAccessMapper.restaurantToRestaurantProducts(restaurant)
        val restaurantEntities = restaurantJpaRepository.findByRestaurantIdAndProductIdIn(restaurant.id.value, productIds)
        // No row: the restaurant doesn't exist, or none of the ordered products is on its menu.
        return restaurantEntities.takeIf { it.isNotEmpty() }
            ?.let { restaurantDataAccessMapper.restaurantEntitiesToRestaurant(it, restaurant.orderDetail) }
    }
}
