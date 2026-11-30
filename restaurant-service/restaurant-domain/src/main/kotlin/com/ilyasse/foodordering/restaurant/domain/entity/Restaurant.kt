package com.ilyasse.foodordering.restaurant.domain.entity

import com.ilyasse.foodordering.common.domain.ddd.AggregateRoot
import com.ilyasse.foodordering.common.domain.valueobject.Money
import com.ilyasse.foodordering.common.domain.valueobject.OrderApprovalStatus
import com.ilyasse.foodordering.common.domain.valueobject.OrderStatus
import com.ilyasse.foodordering.common.domain.valueobject.RestaurantId
import com.ilyasse.foodordering.common.domain.valueobject.sum

/** A restaurant checking an order before preparing it. */
class Restaurant(
    id: RestaurantId,
    val orderDetail: OrderDetail,
    // Defaults to false so a Restaurant built from a request (not loaded from the restaurant's data)
    // is never mistaken for an active one.
    active: Boolean = false,
) : AggregateRoot<RestaurantId>(id) {

    var active: Boolean = active
        private set

    /** Set by [constructOrderApproval], once the order has been checked. */
    var orderApproval: OrderApproval? = null
        private set

    fun validateOrder(failureMessages: MutableList<String>) {
        // order-service checks this when the order is created, but the restaurant may have closed since.
        if (!active)
            failureMessages += "Restaurant with id: ${id.value} is not active"
        if (orderDetail.orderStatus != OrderStatus.PAID)
            failureMessages += "Payment is not completed for order: ${orderDetail.id.value}"

        val totalAmount = orderDetail.products.map { product ->
            if (!product.available)
                failureMessages += "Product with id: ${product.id.value} is not available"
            (product.price ?: Money.zero()) * product.quantity
        }.sum()

        if (totalAmount != orderDetail.totalAmount)
            failureMessages += "Price total is not correct for order: ${orderDetail.id.value}"
    }

    fun constructOrderApproval(orderApprovalStatus: OrderApprovalStatus) {
        orderApproval = OrderApproval(
            restaurantId = id,
            orderId = orderDetail.id,
            approvalStatus = orderApprovalStatus,
        )
    }

    /**
     * Copies what the restaurant's own data says onto this order: whether the restaurant is active, and the
     * name, price and availability of each ordered product found in [catalogue].
     */
    fun confirmRestaurantInformation(active: Boolean, catalogue: List<Product>) {
        this.active = active
        val catalogueById = catalogue.associateBy { it.id }
        orderDetail.products.forEach { product ->
            catalogueById[product.id]?.let {
                product.updateWithConfirmedNamePriceAndAvailability(it.name, it.price, it.available)
            }
        }
    }
}
