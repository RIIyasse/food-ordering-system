package com.ilyasse.foodordering.order.application.service

import com.ilyasse.foodordering.order.application.service.dto.track.TrackOrderQuery
import com.ilyasse.foodordering.order.application.service.dto.track.TrackOrderResponse
import com.ilyasse.foodordering.order.application.service.mapper.OrderDataMapper
import com.ilyasse.foodordering.order.application.service.ports.output.repository.OrderRepository
import com.ilyasse.foodordering.order.domain.core.exception.OrderNotFoundException
import com.ilyasse.foodordering.order.domain.core.valueobject.TrackingId
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional

@Component
class OrderTrackCommandHandler(
    private val orderRepository: OrderRepository,
    private val orderDataMapper: OrderDataMapper
) {
    private val logger = LoggerFactory.getLogger(javaClass)

    @Transactional(readOnly = true)
    fun trackOrder(trackOrderQuery: TrackOrderQuery) : TrackOrderResponse {
        return orderRepository.findByTrackingId(TrackingId(trackOrderQuery.orderTrackingId))
            ?.let (orderDataMapper::orderToTrackOrderResponse)
            ?: run {
                val message = "order with id ${trackOrderQuery.orderTrackingId} not found"
                logger.error(message)
                throw OrderNotFoundException(message)
            }
    }
}