package com.ilyasse.foodordering.customer.adapter.persistence

import org.springframework.data.jpa.repository.JpaRepository
import java.util.UUID

interface CustomerJpaRepository : JpaRepository<CustomerEntity, UUID>
