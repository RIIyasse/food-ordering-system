package com.ilyasse.foodordering.order.application.rest

import com.ilyasse.foodordering.application.log.Loggable
import com.ilyasse.foodordering.order.application.service.dto.create.CreateOrderCommand
import com.ilyasse.foodordering.order.application.service.dto.create.CreateOrderResponse
import com.ilyasse.foodordering.order.application.service.dto.track.TrackOrderQuery
import com.ilyasse.foodordering.order.application.service.dto.track.TrackOrderResponse
import com.ilyasse.foodordering.order.application.service.ports.input.service.OrderApplicationService
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*
import java.util.*

@RestController
@RequestMapping("/orders")
class OrderController(private val orderApplicationService: OrderApplicationService) : Loggable {
    @PostMapping
    fun createOrder(@RequestBody createOrderCommand: CreateOrderCommand): ResponseEntity<CreateOrderResponse> {
        logger.info(
            "Creating order for customer: {} at restaurant: {}",
            createOrderCommand.customerID,
            createOrderCommand.restaurantID
        )
        val createOrderResponse = orderApplicationService.createOrder(createOrderCommand);
        logger.info("Order created with tracking Id : {}", createOrderResponse.orderTrackingId)
        return ResponseEntity.ok(createOrderResponse)
    }

    @GetMapping("/{trackingId}")
    fun getOrderByTrackingId(@PathVariable trackingId: UUID): ResponseEntity<TrackOrderResponse> {
        val trackOrderResponse = orderApplicationService.trackOrder(TrackOrderQuery(trackingId))
        logger.info("Returning order status with tracking id {}", trackOrderResponse.orderTrackingID)
        return ResponseEntity.ok(trackOrderResponse)
    }


}