package com.ilyasse.foodordering.order.application.usecase.trackorder

import com.ilyasse.foodordering.order.application.port.output.persistence.OrderRepository
import com.ilyasse.foodordering.order.application.usecase.trackorder.dto.TrackOrderQuery
import com.ilyasse.foodordering.order.application.usecase.trackorder.dto.TrackOrderResponse
import com.ilyasse.foodordering.order.domain.entity.Order
import com.ilyasse.foodordering.order.domain.exception.OrderNotFoundException
import com.ilyasse.foodordering.order.domain.valueobject.TrackingId
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.validation.annotation.Validated

@Service
@Validated // applies the @Valid constraints declared on TrackOrderUseCase
internal class TrackOrderService(private val orderRepository: OrderRepository) : TrackOrderUseCase {

    private val logger = LoggerFactory.getLogger(javaClass)

    @Transactional(readOnly = true)
    override fun trackOrder(trackOrderQuery: TrackOrderQuery): TrackOrderResponse {
        return orderRepository.findByTrackingId(TrackingId(trackOrderQuery.orderTrackingId))
            ?.let (Order::toDto)
            ?: run {
                val message = "order with id ${trackOrderQuery.orderTrackingId} not found"
                logger.error(message)
                throw OrderNotFoundException(message)
            }
    }
}