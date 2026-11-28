package com.ilyasse.foodordering.restaurant.application.messaging.restaurantapproval.dto

import com.ilyasse.foodordering.common.domain.valueobject.RestaurantOrderStatus
import java.math.BigDecimal
import java.util.UUID
import kotlin.time.Instant

/** A paid order the order service asks the restaurant to approve. */
data class RestaurantApprovalRequest(
    val id: UUID,
    val sagaId: UUID,
    val restaurantId: UUID,
    val orderId: UUID,
    val restaurantOrderStatus: RestaurantOrderStatus,
    val products: List<ProductDTO>,
    val price: BigDecimal,
    val createdAt: Instant,
)

/** An ordered product: which one, and how many. */
data class ProductDTO(
    val id: UUID,
    val quantity: Int,
)
