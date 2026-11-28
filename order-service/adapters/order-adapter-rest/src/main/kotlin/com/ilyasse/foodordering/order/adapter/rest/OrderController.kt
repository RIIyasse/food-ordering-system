package com.ilyasse.foodordering.order.adapter.rest

import com.ilyasse.foodordering.application.log.Loggable
import com.ilyasse.foodordering.order.application.usecase.createorder.CreateOrderUseCase
import com.ilyasse.foodordering.order.application.usecase.createorder.dto.CreateOrderCommand
import com.ilyasse.foodordering.order.application.usecase.createorder.dto.CreateOrderResponse
import com.ilyasse.foodordering.order.application.usecase.trackorder.TrackOrderUseCase
import com.ilyasse.foodordering.order.application.usecase.trackorder.dto.TrackOrderQuery
import com.ilyasse.foodordering.order.application.usecase.trackorder.dto.TrackOrderResponse
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import java.util.UUID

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