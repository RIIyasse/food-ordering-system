package com.ilyasse.foodordering.order.application.service

import com.ilyasse.foodordering.order.application.service.dto.create.CreateOrderCommand
import com.ilyasse.foodordering.order.application.service.dto.create.CreateOrderResponse
import com.ilyasse.foodordering.order.application.service.dto.track.TrackOrderQuery
import com.ilyasse.foodordering.order.application.service.dto.track.TrackOrderResponse
import com.ilyasse.foodordering.order.application.service.ports.input.service.OrderApplicationService
import org.springframework.stereotype.Service
import org.springframework.validation.annotation.Validated

@Service
@Validated
class OrderApplicationServiceImpl(
    private val orderCreateCommandHandler: OrderCreateCommandHandler,
    private val orderTrackCommandHandler: OrderTrackCommandHandler
) : OrderApplicationService {

    override fun createOrder(createOrderCommand: CreateOrderCommand): CreateOrderResponse {
        return orderCreateCommandHandler.createOrder(createOrderCommand)
    }

    override fun trackOrder(trackOrderQuery: TrackOrderQuery): TrackOrderResponse {
        return orderTrackCommandHandler.trackOrder(trackOrderQuery);
    }
}