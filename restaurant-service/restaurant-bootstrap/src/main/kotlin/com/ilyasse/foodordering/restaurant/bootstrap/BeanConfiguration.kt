package com.ilyasse.foodordering.restaurant.bootstrap

import com.ilyasse.foodordering.restaurant.domain.RestaurantDomainService
import com.ilyasse.foodordering.restaurant.domain.RestaurantDomainServiceImpl
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

@Configuration
class BeanConfiguration {
    @Bean
    fun restaurantDomainService(): RestaurantDomainService = RestaurantDomainServiceImpl()
}
