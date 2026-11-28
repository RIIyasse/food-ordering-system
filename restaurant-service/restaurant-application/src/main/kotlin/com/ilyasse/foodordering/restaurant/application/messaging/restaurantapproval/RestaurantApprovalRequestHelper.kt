package com.ilyasse.foodordering.restaurant.application.messaging.restaurantapproval

import com.ilyasse.foodordering.outbox.OutboxStatus
import com.ilyasse.foodordering.restaurant.application.messaging.restaurantapproval.dto.RestaurantApprovalRequest
import com.ilyasse.foodordering.restaurant.application.outbox.scheduler.OrderOutboxHelper
import com.ilyasse.foodordering.restaurant.application.port.output.messaging.RestaurantApprovalResponseMessagePublisher
import com.ilyasse.foodordering.restaurant.application.port.output.persistence.OrderApprovalRepository
import com.ilyasse.foodordering.restaurant.application.port.output.persistence.RestaurantRepository
import com.ilyasse.foodordering.restaurant.domain.RestaurantDomainService
import com.ilyasse.foodordering.restaurant.domain.entity.Restaurant
import com.ilyasse.foodordering.restaurant.domain.exception.RestaurantNotFoundException
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional

/**
 * Runs an approval request in one transaction: the approval and the outbox message that carries the
 * response are saved together. The outbox scheduler publishes the response afterwards.
 *
 * A request can arrive twice (Kafka delivers at least once). If its response was already sent, it is
 * published again instead of deciding twice; the unique index on the outbox table stops two concurrent copies.
 */
@Component
internal class RestaurantApprovalRequestHelper(
    private val restaurantDomainService: RestaurantDomainService,
    private val restaurantRepository: RestaurantRepository,
    private val orderApprovalRepository: OrderApprovalRepository,
    private val orderOutboxHelper: OrderOutboxHelper,
    private val restaurantApprovalResponseMessagePublisher: RestaurantApprovalResponseMessagePublisher,
) {
    private val logger = LoggerFactory.getLogger(javaClass)

    @Transactional
    fun persistOrderApproval(restaurantApprovalRequest: RestaurantApprovalRequest) {
        if (publishIfOutboxMessageProcessed(restaurantApprovalRequest)) {
            logger.info("An outbox message with saga id: {} already saved to database!", restaurantApprovalRequest.sagaId)
            return
        }
        logger.info("Processing restaurant approval for order id: {}", restaurantApprovalRequest.orderId)
        val failureMessages = mutableListOf<String>()
        val restaurant = findRestaurant(restaurantApprovalRequest)
        val orderApprovalEvent = restaurantDomainService.validateOrder(restaurant, failureMessages)
        orderApprovalRepository.save(orderApprovalEvent.orderApproval)
        orderOutboxHelper.saveOrderOutboxMessage(
            orderEventPayload = orderApprovalEvent.toOrderEventPayload(),
            approvalStatus = orderApprovalEvent.orderApproval.approvalStatus,
            outboxStatus = OutboxStatus.STARTED,
            sagaId = restaurantApprovalRequest.sagaId,
        )
    }

    private fun findRestaurant(restaurantApprovalRequest: RestaurantApprovalRequest): Restaurant {
        val restaurant = restaurantApprovalRequest.toDomain()
        val restaurantInformation = restaurantRepository.findRestaurantInformation(restaurant) ?: run {
            logger.error("Restaurant with id {} not found!", restaurant.id.value)
            throw RestaurantNotFoundException("Restaurant with id ${restaurant.id.value} not found!")
        }
        restaurant.confirmRestaurantInformation(restaurantInformation.active, restaurantInformation.orderDetail.products)
        return restaurant
    }

    private fun publishIfOutboxMessageProcessed(restaurantApprovalRequest: RestaurantApprovalRequest): Boolean {
        val orderOutboxMessage = orderOutboxHelper
            .getCompletedOrderOutboxMessageBySagaIdAndOutboxStatus(restaurantApprovalRequest.sagaId, OutboxStatus.COMPLETED)
            ?: return false
        restaurantApprovalResponseMessagePublisher.publish(orderOutboxMessage, orderOutboxHelper::updateOutboxStatus)
        return true
    }
}
