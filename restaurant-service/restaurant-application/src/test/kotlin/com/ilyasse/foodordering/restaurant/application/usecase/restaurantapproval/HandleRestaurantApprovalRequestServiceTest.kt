package com.ilyasse.foodordering.restaurant.application.usecase.restaurantapproval

import com.ilyasse.foodordering.common.domain.valueobject.Money
import com.ilyasse.foodordering.common.domain.valueobject.OrderApprovalStatus
import com.ilyasse.foodordering.common.domain.valueobject.RestaurantOrderStatus
import com.ilyasse.foodordering.restaurant.application.usecase.restaurantapproval.dto.ProductDTO
import com.ilyasse.foodordering.restaurant.application.usecase.restaurantapproval.dto.RestaurantApprovalRequest
import com.ilyasse.foodordering.restaurant.application.outbox.order.OrderSagaOutbox
import com.ilyasse.foodordering.restaurant.application.outbox.order.RestaurantApprovalResponsePayload
import com.ilyasse.foodordering.restaurant.application.port.output.messaging.order.RestaurantApprovalResponsePublisher
import com.ilyasse.foodordering.restaurant.application.port.output.persistence.OrderApprovalRepository
import com.ilyasse.foodordering.restaurant.application.port.output.persistence.OrderSagaRepository
import com.ilyasse.foodordering.restaurant.application.saga.OrderSaga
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
 * Tests an approval request from the input port to what reaches the output ports. The domain and [OrderSagaOutbox]
 * are the real ones; only the repositories and the publisher are mocks.
 */
class HandleRestaurantApprovalRequestServiceTest {
    private val restaurantRepository: RestaurantRepository = mock()
    private val orderApprovalRepository: OrderApprovalRepository = mock()
    private val orderSagaRepository: OrderSagaRepository = mock()
    private val publisher: RestaurantApprovalResponsePublisher = mock()

    private val handleRestaurantApprovalRequestService = HandleRestaurantApprovalRequestService(
        restaurantDomainService = RestaurantDomainServiceImpl(),
        restaurantRepository = restaurantRepository,
        orderApprovalRepository = orderApprovalRepository,
        orderSagaOutbox = OrderSagaOutbox(orderSagaRepository, publisher),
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
        whenever(orderSagaRepository.save(any())).thenAnswer { it.arguments[0] }
    }

    @Test
    fun `saves the approval and the response in order_saga, and publishes its message`() {
        val request = approvalRequest(quantity = 2, price = "100.00")

        handleRestaurantApprovalRequestService.approveOrder(request)

        val approval = argumentCaptor<OrderApproval>().apply { verify(orderApprovalRepository).save(capture()) }.firstValue
        assertThat(approval.approvalStatus).isEqualTo(OrderApprovalStatus.APPROVED)
        assertThat(approval.orderId.value).isEqualTo(request.orderId)
        assertThat(approval.restaurantId.value).isEqualTo(request.restaurantId)

        val saga = savedOrderSaga()
        assertThat(saga.sagaId).isEqualTo(request.sagaId)
        assertThat(saga.type).isEqualTo(ORDER_SAGA_NAME)
        assertThat(saga.approvalStatus).isEqualTo(OrderApprovalStatus.APPROVED)
        assertThat(saga.response.orderId).isEqualTo(request.orderId)
        assertThat(saga.response.failureMessages).isEmpty()
        verify(publisher).publish(request.sagaId, saga.response)
    }

    @Test
    fun `rejects the order when its total is wrong and says why in the response`() {
        handleRestaurantApprovalRequestService.approveOrder(approvalRequest(quantity = 2, price = "90.00"))

        val saga = savedOrderSaga()
        assertThat(saga.approvalStatus).isEqualTo(OrderApprovalStatus.REJECTED)
        assertThat(saga.response.failureMessages).singleElement().asString().startsWith("Price total is not correct")
    }

    @Test
    fun `publishes the response again instead of deciding twice when the request was already answered`() {
        val request = approvalRequest(quantity = 1, price = "50.00")
        val response = response(request)
        whenever(orderSagaRepository.findByTypeAndSagaId(ORDER_SAGA_NAME, request.sagaId)).thenReturn(orderSaga(request, response))

        handleRestaurantApprovalRequestService.approveOrder(request)

        verify(publisher).publish(eq(request.sagaId), eq(response))
        verify(orderApprovalRepository, never()).save(any())
        verify(orderSagaRepository, never()).save(any())
    }

    @Test
    fun `fails when the restaurant is not found`() {
        whenever(restaurantRepository.findRestaurantInformation(any())).thenReturn(null)

        assertThatExceptionOfType(RestaurantNotFoundException::class.java)
            .isThrownBy { handleRestaurantApprovalRequestService.approveOrder(approvalRequest(quantity = 1, price = "50.00")) }
        verify(orderSagaRepository, never()).save(any())
        verify(publisher, never()).publish(any(), any())
    }

    private fun response(request: RestaurantApprovalRequest) = RestaurantApprovalResponsePayload(
        orderId = request.orderId,
        restaurantId = request.restaurantId,
        createdAt = java.time.Instant.now(),
        orderApprovalStatus = OrderApprovalStatus.APPROVED,
    )

    private fun orderSaga(request: RestaurantApprovalRequest, response: RestaurantApprovalResponsePayload) = OrderSaga(
        id = UUID.randomUUID(),
        sagaId = request.sagaId,
        type = ORDER_SAGA_NAME,
        approvalStatus = response.orderApprovalStatus,
        response = response,
        createdAt = Clock.System.now(),
    )

    private fun savedOrderSaga(): OrderSaga =
        argumentCaptor<OrderSaga>().apply { verify(orderSagaRepository).save(capture()) }.firstValue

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
