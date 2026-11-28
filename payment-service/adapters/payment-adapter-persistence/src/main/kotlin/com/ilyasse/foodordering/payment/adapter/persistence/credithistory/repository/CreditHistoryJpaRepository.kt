package com.ilyasse.foodordering.payment.adapter.persistence.credithistory.repository

import com.ilyasse.foodordering.payment.adapter.persistence.credithistory.entity.CreditHistoryEntity
import org.springframework.data.jpa.repository.JpaRepository
import java.util.UUID

interface CreditHistoryJpaRepository : JpaRepository<CreditHistoryEntity, UUID> {
    fun findByCustomerId(customerId: UUID): List<CreditHistoryEntity>
}
