package com.ilyasse.foodordering.order.adapter.persistence.customer.repository

import com.ilyasse.foodordering.order.adapter.persistence.customer.entity.CustomerEntity
import org.springframework.data.jpa.repository.JpaRepository
import java.util.UUID

interface CustomerJpaRepository : JpaRepository<CustomerEntity, UUID>
