package com.ilyasse.foodordering.order.dataaccess.restaurant.repository

import com.ilyasse.foodordering.order.dataaccess.restaurant.entity.RestaurantEntity
import org.springframework.data.jpa.repository.EntityGraph
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import java.util.UUID

// Inherits save, findById, findAll, deleteById, ... from JpaRepository for the future restaurant CRUD.
interface RestaurantJpaRepository : JpaRepository<RestaurantEntity, UUID> {

    // The restaurant with its whole menu in one query.
    @EntityGraph(attributePaths = ["products"])
    @Query("select r from RestaurantEntity r where r.id = :id")
    fun findWithProductsById(@Param("id") id: UUID): RestaurantEntity?
}
