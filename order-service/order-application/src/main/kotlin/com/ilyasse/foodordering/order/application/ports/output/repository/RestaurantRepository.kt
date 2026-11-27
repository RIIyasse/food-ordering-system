package com.ilyasse.foodordering.order.application.ports.output.repository

import com.ilyasse.foodordering.order.domain.entity.Restaurant

interface RestaurantRepository {
    fun findRestaurantInformation(restaurant: Restaurant): Restaurant?
}