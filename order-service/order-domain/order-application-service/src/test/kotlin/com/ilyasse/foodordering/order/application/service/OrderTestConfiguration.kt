package com.ilyasse.foodordering.order.application.service

import com.ilyasse.foodordering.order.application.service.ports.output.publisher.payment.OrderCancelledPaymentRequestMessagePublisher
import com.ilyasse.foodordering.order.application.service.ports.output.publisher.payment.OrderCreatedPaymentRequestMessagePublisher
import com.ilyasse.foodordering.order.application.service.ports.output.publisher.restaurant.OrderPaidRestaurantRequestMessagePublisher
import com.ilyasse.foodordering.order.application.service.ports.output.repository.CustomerRepository
import com.ilyasse.foodordering.order.application.service.ports.output.repository.OrderRepository
import com.ilyasse.foodordering.order.application.service.ports.output.repository.RestaurantRepository
import com.ilyasse.foodordering.order.domain.core.OrderDomainServiceImpl
import org.mockito.Mockito
import org.springframework.boot.autoconfigure.SpringBootApplication
import org.springframework.context.annotation.Bean

@SpringBootApplication(scanBasePackages = ["com.ilyasse.foodordering"])
class OrderTestConfiguration {
    @Bean
    fun orderCreatedPaymentRequestMessagePublisher() : OrderCreatedPaymentRequestMessagePublisher {
        return Mockito.mock(OrderCreatedPaymentRequestMessagePublisher::class.java);
    }
    @Bean
    fun orderCancelledPaymentRequestMessagePublisher() : OrderCancelledPaymentRequestMessagePublisher {
        return Mockito.mock(OrderCancelledPaymentRequestMessagePublisher::class.java);
    }
    @Bean
    fun orderPaidRestaurantRequestMessagePublisher() : OrderPaidRestaurantRequestMessagePublisher {
        return Mockito.mock(OrderPaidRestaurantRequestMessagePublisher::class.java);
    }

    @Bean
    fun orderRepository() : OrderRepository = Mockito.mock(OrderRepository::class.java)
    @Bean
    fun customerRepository() : CustomerRepository = Mockito.mock(CustomerRepository::class.java)
    @Bean
    fun restaurantRepository() : RestaurantRepository = Mockito.mock(RestaurantRepository::class.java)

    @Bean
    fun orderDomainService() : OrderDomainServiceImpl = OrderDomainServiceImpl()
}