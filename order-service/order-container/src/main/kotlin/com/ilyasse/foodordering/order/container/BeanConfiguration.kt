package com.ilyasse.foodordering.order.container

import com.ilyasse.foodordering.order.domain.core.OrderDomainService
import com.ilyasse.foodordering.order.domain.core.OrderDomainServiceImpl
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

@Configuration
class BeanConfiguration {
    @Bean
    fun orderDomainService(): OrderDomainService = OrderDomainServiceImpl()
}
