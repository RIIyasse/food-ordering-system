package com.ilyasse.foodordering.payment.adapter.persistence.creditentry.repository

import com.ilyasse.foodordering.payment.adapter.persistence.creditentry.entity.CreditEntryEntity
import jakarta.persistence.LockModeType
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import java.util.UUID

interface CreditEntryJpaRepository : JpaRepository<CreditEntryEntity, UUID> {

    /**
     * Locks the row (SELECT ... FOR UPDATE) until the transaction ends: two payments of the same customer run one
     * after the other, the second one reading the credit the first one left. Without the lock both read the same
     * credit and the second write overwrites the first (lost update).
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    fun findByCustomerId(customerId: UUID): CreditEntryEntity?
}
