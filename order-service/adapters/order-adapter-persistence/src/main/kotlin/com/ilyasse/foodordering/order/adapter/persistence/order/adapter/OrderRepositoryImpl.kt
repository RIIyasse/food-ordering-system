package com.ilyasse.foodordering.order.adapter.persistence.order.adapter

import com.ilyasse.foodordering.common.domain.valueobject.OrderId
import com.ilyasse.foodordering.order.application.port.output.persistence.OrderRepository
import com.ilyasse.foodordering.order.adapter.persistence.order.mapper.OrderDataAccessMapper
import com.ilyasse.foodordering.order.adapter.persistence.order.repository.OrderJpaRepository
import com.ilyasse.foodordering.order.domain.entity.Order
import com.ilyasse.foodordering.order.domain.valueobject.TrackingId
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Component

@Component
class OrderRepositoryImpl(
    private val orderJpaRepository: OrderJpaRepository,
    private val orderDataAccessMapper: OrderDataAccessMapper,
) : OrderRepository {

    override fun save(order: com.ilyasse.foodordering.order.domain.entity.Order): com.ilyasse.foodordering.order.domain.entity.Order =
        orderDataAccessMapper.orderEntityToOrder(
            orderJpaRepository.save(orderDataAccessMapper.orderToOrderEntity(order)),
        )

    override fun findByTrackingId(trackingId: com.ilyasse.foodordering.order.domain.valueobject.TrackingId): com.ilyasse.foodordering.order.domain.entity.Order? =
        orderJpaRepository.findByTrackingId(trackingId.value)
            ?.let(orderDataAccessMapper::orderEntityToOrder)

    override fun findById(id: OrderId): Order? {
       return orderJpaRepository.findByIdOrNull(id.value)
           ?.let(orderDataAccessMapper::orderEntityToOrder)
    }
}
