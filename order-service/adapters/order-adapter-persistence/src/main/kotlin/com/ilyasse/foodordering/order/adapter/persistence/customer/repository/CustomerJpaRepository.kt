package com.ilyasse.foodordering.order.adapter.persistence.customer.repository

import com.ilyasse.foodordering.order.adapter.persistence.customer.entity.CustomerEntity
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import java.util.UUID

interface CustomerJpaRepository : JpaRepository<CustomerEntity, UUID> {

    /**
     * Inserts the customer, or updates the row with the same id, in one statement. Unlike JPA's save (a select, then
     * an insert or an update), two copies of the same event handled at the same time cannot both try to insert.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(
        value = """
            INSERT INTO customers (id, username, first_name, last_name)
            VALUES (:id, :username, :firstName, :lastName)
            ON CONFLICT (id) DO UPDATE
            SET username = EXCLUDED.username, first_name = EXCLUDED.first_name, last_name = EXCLUDED.last_name
        """,
        nativeQuery = true,
    )
    fun upsert(id: UUID, username: String, firstName: String, lastName: String)

    /** Unlike deleteById, says nothing about whether a row was there: deleting twice is not an error. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM CustomerEntity c WHERE c.id = :id")
    fun deleteCustomer(id: UUID)
}
