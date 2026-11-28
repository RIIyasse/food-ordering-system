package com.ilyasse.foodordering.restaurant.adapter.persistence.orderapproval.adapter

import com.ilyasse.foodordering.restaurant.adapter.persistence.orderapproval.mapper.OrderApprovalDataAccessMapper
import com.ilyasse.foodordering.restaurant.adapter.persistence.orderapproval.repository.OrderApprovalJpaRepository
import com.ilyasse.foodordering.restaurant.application.port.output.persistence.OrderApprovalRepository
import com.ilyasse.foodordering.restaurant.domain.entity.OrderApproval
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
