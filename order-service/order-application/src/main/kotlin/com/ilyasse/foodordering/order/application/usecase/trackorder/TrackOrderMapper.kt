package com.ilyasse.foodordering.order.application.usecase.trackorder

import com.ilyasse.foodordering.order.application.usecase.trackorder.dto.TrackOrderResponse
import com.ilyasse.foodordering.order.domain.entity.Order

internal fun Order.toDto() = TrackOrderResponse(
    trackingId.value,
    orderStatus,
    failureMessages
)