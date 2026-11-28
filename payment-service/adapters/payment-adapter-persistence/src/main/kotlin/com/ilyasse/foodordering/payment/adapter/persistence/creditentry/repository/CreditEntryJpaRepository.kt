package com.ilyasse.foodordering.payment.adapter.persistence.creditentry.repository

import com.ilyasse.foodordering.payment.adapter.persistence.creditentry.entity.CreditEntryEntity
import org.springframework.data.jpa.repository.JpaRepository
import java.util.UUID

interface CreditEntryJpaRepository : JpaRepository<CreditEntryEntity, UUID> {
    fun findByCustomerId(customerId: UUID): CreditEntryEntity?
}
