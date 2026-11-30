package com.ilyasse.foodordering.restaurant.application.usecase.restaurantapproval

import com.ilyasse.foodordering.outbox.OutboxStatus
import com.ilyasse.foodordering.restaurant.application.outbox.order.OrderOutbox
import com.ilyasse.foodordering.restaurant.application.outbox.order.OrderOutboxRelay
import com.ilyasse.foodordering.restaurant.application.outbox.order.toRestaurantApprovalResponse
import com.ilyasse.foodordering.restaurant.application.port.output.messaging.order.RestaurantApprovalResponsePublisher
import com.ilyasse.foodordering.restaurant.application.port.output.persistence.OrderApprovalRepository
import com.ilyasse.foodordering.restaurant.application.port.output.persistence.RestaurantRepository
import com.ilyasse.foodordering.restaurant.application.usecase.restaurantapproval.dto.RestaurantApprovalRequest
import com.ilyasse.foodordering.restaurant.domain.RestaurantDomainService
import com.ilyasse.foodordering.restaurant.domain.entity.Restaurant
import com.ilyasse.foodordering.restaurant.domain.exception.RestaurantNotFoundException
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

/**
 * Runs an approval request in one transaction: the approval and the order outbox row that carries the response
 * are saved together. The outbox relay sends the response once it is committed.
 *
 * A request can arrive twice (Kafka delivers at least once). If its response was already sent, it is sent
 * again instead of deciding twice; the unique index on the outbox table stops two concurrent copies.
 */
@Service
internal class HandleRestaurantApprovalRequestService(
    private val restaurantDomainService: RestaurantDomainService,
    private val restaurantRepository: RestaurantRepository,
    private val orderApprovalRepository: OrderApprovalRepository,
    private val orderOutbox: OrderOutbox,
    private val orderOutboxRelay: OrderOutboxRelay,
    private val restaurantApprovalResponsePublisher: RestaurantApprovalResponsePublisher,
) : HandleRestaurantApprovalRequestUseCase {
    private val logger = LoggerFactory.getLogger(javaClass)

    @Transactional
    override fun approveOrder(restaurantApprovalRequest: RestaurantApprovalRequest) {
        if (resendIfAlreadyAnswered(restaurantApprovalRequest)) return

        logger.info("Processing restaurant approval for order id: {}", restaurantApprovalRequest.orderId)
        val restaurant = findRestaurant(restaurantApprovalRequest)
        val failureMessages = mutableListOf<String>()
        val orderApprovalEvent = restaurantDomainService.validateOrder(restaurant, failureMessages)
        orderApprovalRepository.save(orderApprovalEvent.orderApproval)
        orderOutbox.addResponse(
            response = orderApprovalEvent.toRestaurantApprovalResponse(),
            approvalStatus = orderApprovalEvent.orderApproval.approvalStatus,
            outboxStatus = OutboxStatus.STARTED,
            sagaId = restaurantApprovalRequest.sagaId,
        )
    }

    /** The order as the request describes it, completed with the restaurant's own data (active, prices, availability). */
    private fun findRestaurant(restaurantApprovalRequest: RestaurantApprovalRequest): Restaurant {
        val restaurant = restaurantApprovalRequest.toDomain()
        val restaurantInformation = restaurantRepository.findRestaurantInformation(restaurant) ?: run {
            logger.error("Restaurant with id: {} could not be found!", restaurant.id.value)
            throw RestaurantNotFoundException("Restaurant with id: ${restaurant.id.value} could not be found!")
        }
        restaurant.confirmRestaurantInformation(restaurantInformation.active, restaurantInformation.orderDetail.products)
        return restaurant
    }

    /** The response to this request was already sent: send it again (order-service may have missed it). */
    private fun resendIfAlreadyAnswered(restaurantApprovalRequest: RestaurantApprovalRequest): Boolean {
        val sentResponse = orderOutbox.findSentBySagaId(restaurantApprovalRequest.sagaId) ?: return false
        logger.info(
            "Approval request with saga id: {} is already answered, sending the response again",
            restaurantApprovalRequest.sagaId,
        )
        restaurantApprovalResponsePublisher.publish(sentResponse, orderOutboxRelay::updateOutboxStatus)
        return true
    }
}
