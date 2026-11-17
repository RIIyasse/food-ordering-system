package com.ilyasse.foodordering.order.application.service

import com.ilyasse.foodordering.order.application.service.dto.track.TrackOrderQuery
import com.ilyasse.foodordering.order.application.service.dto.track.TrackOrderResponse
import org.springframework.stereotype.Component

@Component
class OrderTrackCommandHandler {
    fun trackOrder(trackOrderQuery: TrackOrderQuery) : TrackOrderResponse {
        return null;
    }
}