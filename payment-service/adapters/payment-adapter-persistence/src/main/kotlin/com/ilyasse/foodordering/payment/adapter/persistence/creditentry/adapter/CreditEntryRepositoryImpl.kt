package com.ilyasse.foodordering.payment.adapter.persistence.creditentry.adapter

import com.ilyasse.foodordering.common.domain.valueobject.CustomerId
import com.ilyasse.foodordering.payment.adapter.persistence.creditentry.mapper.CreditEntryDataAccessMapper
import com.ilyasse.foodordering.payment.adapter.persistence.creditentry.repository.CreditEntryJpaRepository
import com.ilyasse.foodordering.payment.application.port.output.persistence.CreditEntryRepository
import com.ilyasse.foodordering.payment.domain.entity.CreditEntry
import org.springframework.stereotype.Component

@Component
class CreditEntryRepositoryImpl(
    private val creditEntryJpaRepository: CreditEntryJpaRepository,
    private val creditEntryDataAccessMapper: CreditEntryDataAccessMapper,
) : CreditEntryRepository {

    override fun save(creditEntry: CreditEntry): CreditEntry =
        creditEntryDataAccessMapper.creditEntryEntityToCreditEntry(
            creditEntryJpaRepository.save(creditEntryDataAccessMapper.creditEntryToCreditEntryEntity(creditEntry)),
        )

    override fun findByCustomerId(customerId: CustomerId): CreditEntry? =
        creditEntryJpaRepository.findByCustomerId(customerId.value)
            ?.let(creditEntryDataAccessMapper::creditEntryEntityToCreditEntry)
}
