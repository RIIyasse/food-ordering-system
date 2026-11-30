package com.ilyasse.foodordering.restaurant.application.usecase.restaurantapproval

import com.ilyasse.foodordering.common.domain.valueobject.Money
import com.ilyasse.foodordering.common.domain.valueobject.OrderApprovalStatus
import com.ilyasse.foodordering.common.domain.valueobject.RestaurantOrderStatus
import com.ilyasse.foodordering.outbox.OutboxStatus
import com.ilyasse.foodordering.restaurant.application.usecase.restaurantapproval.dto.ProductDTO
import com.ilyasse.foodordering.restaurant.application.usecase.restaurantapproval.dto.RestaurantApprovalRequest
import com.ilyasse.foodordering.restaurant.application.outbox.order.OrderOutbox
import com.ilyasse.foodordering.restaurant.application.outbox.order.OrderOutboxMessage
import com.ilyasse.foodordering.restaurant.application.outbox.order.OrderOutboxRelay
import com.ilyasse.foodordering.restaurant.application.port.output.messaging.order.RestaurantApprovalResponsePublisher
import com.ilyasse.foodordering.restaurant.application.port.output.persistence.OrderApprovalRepository
import com.ilyasse.foodordering.restaurant.application.port.output.persistence.OrderOutboxRepository
import com.ilyasse.foodordering.restaurant.application.port.output.persistence.RestaurantRepository
import com.ilyasse.foodordering.restaurant.domain.RestaurantDomainServiceImpl
import com.ilyasse.foodordering.restaurant.domain.entity.OrderApproval
import com.ilyasse.foodordering.restaurant.domain.entity.OrderDetail
import com.ilyasse.foodordering.restaurant.domain.entity.Product
import com.ilyasse.foodordering.restaurant.domain.entity.Restaurant
import com.ilyasse.foodordering.restaurant.domain.exception.RestaurantNotFoundException
import com.ilyasse.foodordering.restaurant.domain.valueobject.ProductId
import com.ilyasse.foodordering.saga.SagaConstants.ORDER_SAGA_NAME
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatExceptionOfType
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.math.BigDecimal
import java.util.UUID
import kotlin.time.Clock

/**
 * Tests an approval request from the input port to what reaches the output ports. The domain and the
 * order outbox are the real ones; only the repositories and the publisher are mocks.
 */
class HandleRestaurantApprovalRequestServiceTest {
    private val restaurantRepository: RestaurantRepository = mock()
    private val orderApprovalRepository: OrderApprovalRepository = mock()
    private val orderOutboxRepository: OrderOutboxRepository = mock()
    private val publisher: RestaurantApprovalResponsePublisher = mock()
    private val orderOutbox = OrderOutbox(orderOutboxRepository)

    private val handleRestaurantApprovalRequestService = HandleRestaurantApprovalRequestService(
        restaurantDomainService = RestaurantDomainServiceImpl(),
        restaurantRepository = restaurantRepository,
        orderApprovalRepository = orderApprovalRepository,
        orderOutbox = orderOutbox,
        orderOutboxRelay = OrderOutboxRelay(orderOutbox, publisher),
        restaurantApprovalResponsePublisher = publisher,
    )

    private val burgerId = UUID.randomUUID()

    @BeforeEach
    fun stubPorts() {
        // The restaurant's data: one available product at 50.00, whatever the request asked for.
        whenever(restaurantRepository.findRestaurantInformation(any())).thenAnswer {
            val requested = it.arguments[0] as Restaurant
            Restaurant(
                id = requested.id,
                orderDetail = OrderDetail(
                    requested.orderDetail.id, requested.orderDetail.orderStatus, requested.orderDetail.totalAmount,
                    listOf(Product(ProductId(burgerId), name = "burger", price = Money("50.00"), available = true)),
                ),
                active = true,
            )
        }
        whenever(orderOutboxRepository.save(any())).thenAnswer { it.arguments[0] }
    }

    @Test
    fun `saves the approval and a STARTED outbox message with the response`() {
        val request = approvalRequest(quantity = 2, price = "100.00")

        handleRestaurantApprovalRequestService.approveOrder(request)

        val approval = argumentCaptor<OrderApproval>().apply { verify(orderApprovalRepository).save(capture()) }.firstValue
        assertThat(approval.approvalStatus).isEqualTo(OrderApprovalStatus.APPROVED)
        assertThat(approval.orderId.value).isEqualTo(request.orderId)
        assertThat(approval.restaurantId.value).isEqualTo(request.restaurantId)

        val outbox = savedOutboxMessage()
        assertThat(outbox.sagaId).isEqualTo(request.sagaId)
        assertThat(outbox.type).isEqualTo(ORDER_SAGA_NAME)
        assertThat(outbox.outboxStatus).isEqualTo(OutboxStatus.STARTED)
        assertThat(outbox.approvalStatus).isEqualTo(OrderApprovalStatus.APPROVED)
        assertThat(outbox.payload.orderId).isEqualTo(request.orderId)
        assertThat(outbox.payload.failureMessages).isEmpty()
    }

    @Test
    fun `rejects the order when its total is wrong and says why in the response`() {
        handleRestaurantApprovalRequestService.approveOrder(approvalRequest(quantity = 2, price = "90.00"))

        val outbox = savedOutboxMessage()
        assertThat(outbox.approvalStatus).isEqualTo(OrderApprovalStatus.REJECTED)
        assertThat(outbox.payload.failureMessages).singleElement().asString().startsWith("Price total is not correct")
    }

    @Test
    fun `publishes the response again instead of deciding twice when the request was already answered`() {
        val request = approvalRequest(quantity = 1, price = "50.00")
        val alreadySent = mock<OrderOutboxMessage>()
        whenever(orderOutboxRepository.findByTypeAndSagaIdAndOutboxStatus(ORDER_SAGA_NAME, request.sagaId, OutboxStatus.COMPLETED))
            .thenReturn(alreadySent)

        handleRestaurantApprovalRequestService.approveOrder(request)

        verify(publisher).publish(eq(alreadySent), any())
        verify(orderApprovalRepository, never()).save(any())
        verify(orderOutboxRepository, never()).save(any())
    }

    @Test
    fun `fails when the restaurant is not found`() {
        whenever(restaurantRepository.findRestaurantInformation(any())).thenReturn(null)

        assertThatExceptionOfType(RestaurantNotFoundException::class.java)
            .isThrownBy { handleRestaurantApprovalRequestService.approveOrder(approvalRequest(quantity = 1, price = "50.00")) }
        verify(orderOutboxRepository, never()).save(any())
    }

    private fun savedOutboxMessage(): OrderOutboxMessage =
        argumentCaptor<OrderOutboxMessage>().apply { verify(orderOutboxRepository).save(capture()) }.firstValue

    private fun approvalRequest(quantity: Int, price: String) = RestaurantApprovalRequest(
        id = UUID.randomUUID(),
        sagaId = UUID.randomUUID(),
        restaurantId = UUID.randomUUID(),
        orderId = UUID.randomUUID(),
        restaurantOrderStatus = RestaurantOrderStatus.PAID,
        products = listOf(ProductDTO(burgerId, quantity)),
        price = BigDecimal(price),
        createdAt = Clock.System.now(),
    )
}
