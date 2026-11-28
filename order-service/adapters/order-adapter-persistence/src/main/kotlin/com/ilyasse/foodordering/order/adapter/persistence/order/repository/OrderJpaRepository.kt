package com.ilyasse.foodordering.order.adapter.persistence.order.repository

import com.ilyasse.foodordering.order.adapter.persistence.order.entity.OrderEntity
import org.springframework.data.jpa.repository.EntityGraph
import org.springframework.data.jpa.repository.JpaRepository
import java.util.UUID

interface OrderJpaRepository : JpaRepository<OrderEntity, UUID> {

    @EntityGraph(attributePaths = ["address", "items"])
    fun findByTrackingId(trackingId: UUID): OrderEntity?
}
