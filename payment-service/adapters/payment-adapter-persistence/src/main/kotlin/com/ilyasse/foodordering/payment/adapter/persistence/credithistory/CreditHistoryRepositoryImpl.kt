package com.ilyasse.foodordering.payment.adapter.persistence.credithistory

import com.ilyasse.foodordering.common.domain.valueobject.CustomerId

import com.ilyasse.foodordering.payment.application.port.CreditHistoryRepository
import com.ilyasse.foodordering.payment.domain.CreditHistory
import org.springframework.stereotype.Component

@Component
class CreditHistoryRepositoryImpl(
    private val creditHistoryJpaRepository: CreditHistoryJpaRepository,
    private val creditHistoryDataAccessMapper: CreditHistoryDataAccessMapper,
) : CreditHistoryRepository {

    override fun save(creditHistory: CreditHistory): CreditHistory =
        creditHistoryDataAccessMapper.creditHistoryEntityToCreditHistory(
            creditHistoryJpaRepository.save(creditHistoryDataAccessMapper.creditHistoryToCreditHistoryEntity(creditHistory)),
        )

    override fun findByCustomerId(customerId: CustomerId): List<CreditHistory> =
        creditHistoryJpaRepository.findByCustomerId(customerId.value)
            .map(creditHistoryDataAccessMapper::creditHistoryEntityToCreditHistory)
}
