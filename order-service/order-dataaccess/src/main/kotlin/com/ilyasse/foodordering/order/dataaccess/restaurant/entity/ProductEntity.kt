package com.ilyasse.foodordering.order.dataaccess.restaurant.entity

import com.ilyasse.foodordering.order.dataaccess.BaseEntity
import jakarta.persistence.Entity
import jakarta.persistence.FetchType
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.Table
import java.math.BigDecimal
import java.util.UUID

/** A product of a restaurant's menu; its price is the restaurant's price. Set [restaurant] with RestaurantEntity.addProduct. */
@Table(name = "products")
@Entity
class ProductEntity(
    @Id
    var id: UUID,
    var name: String,
    var price: BigDecimal,
) : BaseEntity<UUID>() {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "RESTAURANT_ID")
    var restaurant: RestaurantEntity? = null

    override fun entityId(): UUID = id
}
