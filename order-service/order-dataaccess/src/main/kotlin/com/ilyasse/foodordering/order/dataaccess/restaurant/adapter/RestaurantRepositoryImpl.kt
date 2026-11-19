package com.ilyasse.foodordering.order.dataaccess.restaurant.adapter

import com.ilyasse.foodordering.order.application.service.ports.output.repository.RestaurantRepository
import com.ilyasse.foodordering.order.dataaccess.restaurant.mapper.RestaurantDataAccessMapper
import com.ilyasse.foodordering.order.dataaccess.restaurant.repository.RestaurantJpaRepository
import com.ilyasse.foodordering.order.domain.core.entity.Restaurant
import org.springframework.stereotype.Component

@Component
class RestaurantRepositoryImpl(
    private val restaurantJpaRepository: RestaurantJpaRepository,
    private val restaurantDataAccessMapper: RestaurantDataAccessMapper,
) : RestaurantRepository {

    override fun findRestaurantInformation(restaurant: Restaurant): Restaurant? {
        val productIds = restaurantDataAccessMapper.restaurantToRestaurantProducts(restaurant)
        return restaurantJpaRepository.findWithProductsById(restaurant.id.value)
            ?.let { restaurantDataAccessMapper.restaurantEntityToRestaurant(it, productIds) }
    }
}
