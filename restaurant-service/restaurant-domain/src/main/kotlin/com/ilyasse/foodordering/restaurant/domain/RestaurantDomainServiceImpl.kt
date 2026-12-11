package com.ilyasse.foodordering.restaurant.domain

import com.ilyasse.foodordering.common.domain.valueobject.OrderApprovalStatus

import org.slf4j.LoggerFactory

class RestaurantDomainServiceImpl : RestaurantDomainService {

    private val log = LoggerFactory.getLogger(javaClass)

    override fun validateOrder(restaurant: Restaurant, failureMessages: MutableList<String>): OrderApprovalEvent {
        val orderId = restaurant.orderDetail.id.value
        log.info("Validating order with id: {}", orderId)
        restaurant.validateOrder(failureMessages)

        if (failureMessages.isEmpty()) {
            log.info("Order is approved for order id: {}", orderId)
            restaurant.constructOrderApproval(OrderApprovalStatus.APPROVED)
            return OrderApprovedEvent(restaurant.id, checkNotNull(restaurant.orderApproval), emptyList())
        }
        log.info("Order is rejected for order id: {}", orderId)
        restaurant.constructOrderApproval(OrderApprovalStatus.REJECTED)
        return OrderRejectedEvent(restaurant.id, checkNotNull(restaurant.orderApproval), failureMessages.toList())
    }
}
