package com.ilyasse.foodordering.restaurant.domain

import com.ilyasse.foodordering.common.domain.valueobject.Money
import com.ilyasse.foodordering.common.domain.valueobject.OrderApprovalStatus
import com.ilyasse.foodordering.common.domain.valueobject.OrderId
import com.ilyasse.foodordering.common.domain.valueobject.OrderStatus
import com.ilyasse.foodordering.common.domain.valueobject.RestaurantId
import com.ilyasse.foodordering.restaurant.domain.entity.OrderDetail
import com.ilyasse.foodordering.restaurant.domain.entity.Product
import com.ilyasse.foodordering.restaurant.domain.entity.Restaurant
import com.ilyasse.foodordering.restaurant.domain.event.OrderApprovedEvent
import com.ilyasse.foodordering.restaurant.domain.event.OrderRejectedEvent
import com.ilyasse.foodordering.restaurant.domain.valueobject.ProductId
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import java.util.UUID

/**
 * The approval rules, tested on plain domain objects: no Spring, no mocks.
 *
 * An order arrives the way the application service builds it from a request: each product carries only
 * its id and quantity. [Restaurant.confirmRestaurantInformation] copies the catalogue's values onto it.
 */
class RestaurantDomainServiceImplTest {
    private val restaurantDomainService = RestaurantDomainServiceImpl()
    private val failureMessages = mutableListOf<String>()

    // The restaurant's catalogue.
    private val burger = catalogueProduct("50.00", available = true)
    private val pizza = catalogueProduct("40.00", available = true)
    private val soldOut = catalogueProduct("25.00", available = false)

    @Test
    fun `approves a paid order whose products are available and correctly priced`() {
        val restaurant = order(total = "140.00", ordered(burger, 2), ordered(pizza, 1))

        val event = restaurantDomainService.validateOrder(restaurant, failureMessages)

        assertThat(event).isInstanceOf(OrderApprovedEvent::class.java)
        assertThat(event.failureMessages).isEmpty()
        assertThat(event.orderApproval.approvalStatus).isEqualTo(OrderApprovalStatus.APPROVED)
        assertThat(event.orderApproval.orderId).isEqualTo(restaurant.orderDetail.id)
        assertThat(event.aggregateId).isEqualTo(restaurant.id)
    }

    @Test
    fun `rejects an order that is not paid`() {
        val restaurant = order(total = "50.00", ordered(burger, 1), status = OrderStatus.PENDING)

        val event = restaurantDomainService.validateOrder(restaurant, failureMessages)

        assertThat(event).isInstanceOf(OrderRejectedEvent::class.java)
        assertThat(event.orderApproval.approvalStatus).isEqualTo(OrderApprovalStatus.REJECTED)
        assertThat(event.failureMessages)
            .containsExactly("Payment is not completed for order: ${restaurant.orderDetail.id.value}")
    }

    @Test
    fun `rejects an order with an unavailable product`() {
        val restaurant = order(total = "25.00", ordered(soldOut, 1))

        val event = restaurantDomainService.validateOrder(restaurant, failureMessages)

        assertThat(event).isInstanceOf(OrderRejectedEvent::class.java)
        assertThat(event.failureMessages).containsExactly("Product with id: ${soldOut.id.value} is not available")
    }

    @Test
    fun `rejects an order whose total does not match the catalogue prices`() {
        val restaurant = order(total = "90.00", ordered(burger, 2)) // the catalogue says 2 x 50.00

        val event = restaurantDomainService.validateOrder(restaurant, failureMessages)

        assertThat(event.failureMessages)
            .containsExactly("Price total is not correct for order: ${restaurant.orderDetail.id.value}")
    }

    @Test
    fun `rejects a product the restaurant does not sell`() {
        val unknown = Product(ProductId(UUID.randomUUID()), quantity = 1) // not in the catalogue
        val restaurant = order(total = "0.00", unknown)

        val event = restaurantDomainService.validateOrder(restaurant, failureMessages)

        assertThat(event.failureMessages).containsExactly("Product with id: ${unknown.id.value} is not available")
    }

    @Test
    fun `rejects an order of a restaurant that is not active`() {
        val restaurant = order(total = "50.00", ordered(burger, 1), active = false)

        val event = restaurantDomainService.validateOrder(restaurant, failureMessages)

        assertThat(event).isInstanceOf(OrderRejectedEvent::class.java)
        assertThat(event.failureMessages).containsExactly("Restaurant with id: ${restaurant.id.value} is not active")
    }

    private fun catalogueProduct(price: String, available: Boolean) =
        Product(ProductId(UUID.randomUUID()), name = "product", price = Money(price), available = available)

    /** An ordered product: the catalogue product's id and a quantity, nothing else. */
    private fun ordered(catalogueProduct: Product, quantity: Int) = Product(catalogueProduct.id, quantity)

    private fun order(
        total: String,
        vararg products: Product,
        status: OrderStatus = OrderStatus.PAID,
        active: Boolean = true,
    ): Restaurant {
        val restaurant = Restaurant(
            id = RestaurantId.new(),
            orderDetail = OrderDetail(OrderId.new(), status, Money(total), products.toList()),
        )
        restaurant.confirmRestaurantInformation(active = active, catalogue = listOf(burger, pizza, soldOut))
        return restaurant
    }
}
