package com.ilyasse.foodordering.restaurant.adapter.persistence.orderapproval.repository

import com.ilyasse.foodordering.restaurant.adapter.persistence.orderapproval.entity.OrderApprovalEntity
import org.springframework.data.jpa.repository.JpaRepository
import java.util.UUID

interface OrderApprovalJpaRepository : JpaRepository<OrderApprovalEntity, UUID>
