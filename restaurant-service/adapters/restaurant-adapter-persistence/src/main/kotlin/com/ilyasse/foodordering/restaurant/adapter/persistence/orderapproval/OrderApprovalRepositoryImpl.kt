package com.ilyasse.foodordering.restaurant.adapter.persistence.orderapproval

import com.ilyasse.foodordering.restaurant.application.port.OrderApprovalRepository
import com.ilyasse.foodordering.restaurant.domain.OrderApproval
import org.springframework.stereotype.Component

@Component
class OrderApprovalRepositoryImpl(
    private val orderApprovalJpaRepository: OrderApprovalJpaRepository,
    private val orderApprovalDataAccessMapper: OrderApprovalDataAccessMapper,
) : OrderApprovalRepository {

    override fun save(orderApproval: OrderApproval): OrderApproval =
        orderApprovalDataAccessMapper.orderApprovalEntityToOrderApproval(
            orderApprovalJpaRepository.save(orderApprovalDataAccessMapper.orderApprovalToOrderApprovalEntity(orderApproval)),
        )
}
