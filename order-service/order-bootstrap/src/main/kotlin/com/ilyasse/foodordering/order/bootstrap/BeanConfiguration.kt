package com.ilyasse.foodordering.order.bootstrap

import com.ilyasse.foodordering.order.domain.OrderDomainService
import com.ilyasse.foodordering.order.domain.OrderDomainServiceImpl
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

@Configuration
class BeanConfiguration {
    @Bean
    fun orderDomainService(): OrderDomainService = OrderDomainServiceImpl()
}
