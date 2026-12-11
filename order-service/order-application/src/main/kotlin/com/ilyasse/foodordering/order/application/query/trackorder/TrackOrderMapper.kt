package com.ilyasse.foodordering.order.application.query.trackorder

import com.ilyasse.foodordering.order.domain.Order

internal fun Order.toDto() = TrackOrderResponse(
    trackingId.value,
    orderStatus,
    failureMessages
)