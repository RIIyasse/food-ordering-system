package com.ilyasse.foodordering.order.dataaccess.restaurant.entity

import com.ilyasse.foodordering.order.dataaccess.BaseEntity
import jakarta.persistence.CascadeType
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.OneToMany
import jakarta.persistence.Table
import java.util.UUID

/**
 * A restaurant and its menu. The restaurant owns its products: they are created, updated and deleted through it
 * (cascade), and a product removed from [products] is deleted from the database (orphanRemoval).
 */
@Table(name = "restaurants")
@Entity
class RestaurantEntity(
    @Id
    var id: UUID,
    var name: String,
    var active: Boolean,
) : BaseEntity<UUID>() {

    @OneToMany(mappedBy = "restaurant", cascade = [CascadeType.ALL], orphanRemoval = true)
    var products: MutableList<ProductEntity> = mutableListOf()
        protected set // change the menu with addProduct/removeProduct, which keep both sides in sync

    fun addProduct(product: ProductEntity) {
        products.add(product)
        product.restaurant = this
    }

    fun removeProduct(product: ProductEntity) {
        products.remove(product)
        product.restaurant = null
    }

    override fun entityId(): UUID = id
}
