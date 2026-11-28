package com.ilyasse.foodordering.payment.bootstrap

import com.ilyasse.foodordering.payment.domain.PaymentDomainService
import com.ilyasse.foodordering.payment.domain.PaymentDomainServiceImpl
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

@Configuration
class BeanConfiguration {
    @Bean
    fun paymentDomainService(): PaymentDomainService = PaymentDomainServiceImpl()
}
