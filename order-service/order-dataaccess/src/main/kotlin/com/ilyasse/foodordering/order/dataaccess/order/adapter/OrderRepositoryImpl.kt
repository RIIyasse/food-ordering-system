package com.ilyasse.foodordering.order.dataaccess.order.adapter

import com.ilyasse.foodordering.order.application.service.ports.output.repository.OrderRepository
import com.ilyasse.foodordering.order.dataaccess.order.mapper.OrderDataAccessMapper
import com.ilyasse.foodordering.order.dataaccess.order.repository.OrderJpaRepository
import com.ilyasse.foodordering.order.domain.core.entity.Order
import com.ilyasse.foodordering.order.domain.core.valueobject.TrackingId
import org.springframework.stereotype.Component

@Component
class OrderRepositoryImpl(
    private val orderJpaRepository: OrderJpaRepository,
    private val orderDataAccessMapper: OrderDataAccessMapper,
) : OrderRepository {

    override fun save(order: Order): Order =
        orderDataAccessMapper.orderEntityToOrder(
            orderJpaRepository.save(orderDataAccessMapper.orderToOrderEntity(order)),
        )

    override fun findByTrackingId(trackingId: TrackingId): Order? =
        orderJpaRepository.findByTrackingId(trackingId.value)
            ?.let(orderDataAccessMapper::orderEntityToOrder)
}
