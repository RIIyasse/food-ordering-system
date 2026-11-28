package com.ilyasse.foodordering.order.application.messaging.restaurantresponse.dto

import com.ilyasse.foodordering.common.domain.valueobject.OrderApprovalStatus
import kotlin.time.Instant

data class RestaurantApprovalResponse (
    val id: String,
    val sagaId: String,
    val orderId: String,
    val restaurantId: String,
    val createdAt: Instant,
    val orderApprovalStatus: OrderApprovalStatus,
    val failureMessages: MutableList<String>
){
}