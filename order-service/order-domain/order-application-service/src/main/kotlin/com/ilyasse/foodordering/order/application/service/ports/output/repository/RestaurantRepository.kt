package com.ilyasse.foodordering.order.application.service.ports.output.repository

import com.ilyasse.foodordering.order.domain.core.entity.Restaurant

interface RestaurantRepository {
    fun findRestaurantInformation(restaurant: Restaurant): Restaurant?
}