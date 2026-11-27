package com.ilyasse.foodordering.order.application.port.output.persistence

import com.ilyasse.foodordering.order.domain.entity.Restaurant

interface RestaurantRepository {
    fun findRestaurantInformation(restaurant: Restaurant): Restaurant?
}