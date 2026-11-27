package com.ilyasse.foodordering.order.application.trackorder

import com.ilyasse.foodordering.order.application.port.input.usecase.dto.trackorder.TrackOrderQuery
import com.ilyasse.foodordering.order.application.port.input.usecase.dto.trackorder.TrackOrderResponse
import com.ilyasse.foodordering.order.application.mapper.OrderDataMapper
import com.ilyasse.foodordering.order.application.port.output.persistence.OrderRepository
import com.ilyasse.foodordering.order.domain.exception.OrderNotFoundException
import com.ilyasse.foodordering.order.domain.valueobject.TrackingId
import org.slf4j.LoggerFactory
import com.ilyasse.foodordering.order.application.port.input.usecase.TrackOrderUseCase
import org.springframework.stereotype.Service
import org.springframework.validation.annotation.Validated
import org.springframework.transaction.annotation.Transactional

@Service
@Validated // applies the @Valid constraints declared on TrackOrderUseCase
internal class TrackOrderService(
    private val orderRepository: OrderRepository,
    private val orderDataMapper: OrderDataMapper
) : TrackOrderUseCase {
    private val logger = LoggerFactory.getLogger(javaClass)

    @Transactional(readOnly = true)
    override fun trackOrder(trackOrderQuery: TrackOrderQuery) : TrackOrderResponse {
        return orderRepository.findByTrackingId(TrackingId(trackOrderQuery.orderTrackingId))
            ?.let (orderDataMapper::orderToTrackOrderResponse)
            ?: run {
                val message = "order with id ${trackOrderQuery.orderTrackingId} not found"
                logger.error(message)
                throw OrderNotFoundException(message)
            }
    }
}