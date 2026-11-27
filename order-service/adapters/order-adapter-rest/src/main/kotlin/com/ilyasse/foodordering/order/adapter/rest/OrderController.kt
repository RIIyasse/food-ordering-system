package com.ilyasse.foodordering.order.adapter.rest

import com.ilyasse.foodordering.application.log.Loggable
import com.ilyasse.foodordering.order.application.port.input.usecase.dto.createorder.CreateOrderCommand
import com.ilyasse.foodordering.order.application.port.input.usecase.dto.createorder.CreateOrderResponse
import com.ilyasse.foodordering.order.application.port.input.usecase.dto.trackorder.TrackOrderQuery
import com.ilyasse.foodordering.order.application.port.input.usecase.dto.trackorder.TrackOrderResponse
import com.ilyasse.foodordering.order.application.port.input.usecase.CreateOrderUseCase
import com.ilyasse.foodordering.order.application.port.input.usecase.TrackOrderUseCase
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*
import java.util.*

@RestController
@RequestMapping("/orders")
class OrderController(
    private val createOrderUseCase: CreateOrderUseCase,
    private val trackOrderUseCase: TrackOrderUseCase,
) : Loggable {
    @PostMapping
    fun createOrder(@RequestBody createOrderCommand: CreateOrderCommand): ResponseEntity<CreateOrderResponse> {
        logger.info(
            "Creating order for customer: {} at restaurant: {}",
            createOrderCommand.customerId,
            createOrderCommand.restaurantId
        )
        val createOrderResponse = createOrderUseCase.createOrder(createOrderCommand)
        logger.info("Order created with tracking Id : {}", createOrderResponse.orderTrackingId)
        return ResponseEntity.ok(createOrderResponse)
    }

    @GetMapping("/{trackingId}")
    fun getOrderByTrackingId(@PathVariable trackingId: UUID): ResponseEntity<TrackOrderResponse> {
        val trackOrderResponse = trackOrderUseCase.trackOrder(TrackOrderQuery(trackingId))
        logger.info("Returning order status with tracking id {}", trackOrderResponse.orderTrackingId)
        return ResponseEntity.ok(trackOrderResponse)
    }
}