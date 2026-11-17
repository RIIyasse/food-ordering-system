package com.ilyasse.foodordering.order.application.service.dto.message

import com.ilyasse.foodordering.common.domain.valueobject.OrderApprovalStatus
import kotlin.time.Instant

data class RestaurantApprovalResponse (
    val id: String,
    val sagaID: String,
    val orderID: String,
    val restaurantID: String,
    val createdAt: Instant,
    val orderApprovalStatus: OrderApprovalStatus,
    val failureMessages: MutableList<String>
){
}