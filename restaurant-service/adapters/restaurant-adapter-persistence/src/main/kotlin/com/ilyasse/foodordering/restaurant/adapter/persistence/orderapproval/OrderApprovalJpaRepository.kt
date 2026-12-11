package com.ilyasse.foodordering.restaurant.adapter.persistence.orderapproval

import org.springframework.data.jpa.repository.JpaRepository
import java.util.UUID

interface OrderApprovalJpaRepository : JpaRepository<OrderApprovalEntity, UUID>
