package com.ilyasse.foodordering.order.adapter.persistence.order

import com.ilyasse.foodordering.common.domain.valueobject.OrderId
import com.ilyasse.foodordering.order.application.port.OrderRepository

import com.ilyasse.foodordering.order.domain.Order
import com.ilyasse.foodordering.order.domain.TrackingId
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Component

@Component
class OrderRepositoryImpl(
    private val orderJpaRepository: OrderJpaRepository,
    private val orderDataAccessMapper: OrderDataAccessMapper,
) : OrderRepository {

    override fun save(order: com.ilyasse.foodordering.order.domain.Order): com.ilyasse.foodordering.order.domain.Order =
        orderDataAccessMapper.orderEntityToOrder(
            orderJpaRepository.save(orderDataAccessMapper.orderToOrderEntity(order)),
        )

    override fun findByTrackingId(trackingId: com.ilyasse.foodordering.order.domain.TrackingId): com.ilyasse.foodordering.order.domain.Order? =
        orderJpaRepository.findByTrackingId(trackingId.value)
            ?.let(orderDataAccessMapper::orderEntityToOrder)

    override fun findById(id: OrderId): Order? {
       return orderJpaRepository.findByIdOrNull(id.value)
           ?.let(orderDataAccessMapper::orderEntityToOrder)
    }
}
