package com.ilyasse.foodordering.order.application.port

import com.ilyasse.foodordering.order.domain.Restaurant

interface RestaurantRepository {
    fun findRestaurantInformation(restaurant: Restaurant): Restaurant?
}