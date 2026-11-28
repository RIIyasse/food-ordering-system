package com.ilyasse.foodordering.restaurant.application.port.output.persistence

import com.ilyasse.foodordering.restaurant.domain.entity.Restaurant

interface RestaurantRepository {
    /**
     * The restaurant's own data for the order in [restaurant]: whether it is active, and the catalogue entry
     * (name, price, availability) of each ordered product it sells, as the products of the returned order detail.
     * Null when the restaurant does not exist or sells none of the ordered products.
     */
    fun findRestaurantInformation(restaurant: Restaurant): Restaurant?
}
