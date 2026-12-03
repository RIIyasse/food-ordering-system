package com.ilyasse.foodordering.order.adapter.persistence.customer.repository

import com.ilyasse.foodordering.order.adapter.persistence.customer.entity.CustomerEntity
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import java.util.UUID

interface CustomerJpaRepository : JpaRepository<CustomerEntity, UUID> {

    fun findByIdAndDeletedFalse(id: UUID): CustomerEntity?

    /**
     * Inserts the customer, or updates the row with the same id when its version is older, in one statement; a
     * delete is the same write with [deleted] true. Returns 1 when it wrote, 0 when the row was already at [version]
     * or newer (the event came twice, or late). Unlike JPA's save (a select, then an insert or an update), two copies
     * of the same event handled at the same time cannot both try to insert.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(
        value = """
            INSERT INTO customers (id, username, first_name, last_name, version, deleted)
            VALUES (:id, :username, :firstName, :lastName, :version, :deleted)
            ON CONFLICT (id) DO UPDATE
            SET username = EXCLUDED.username, first_name = EXCLUDED.first_name, last_name = EXCLUDED.last_name,
                version = EXCLUDED.version, deleted = EXCLUDED.deleted
            WHERE customers.version < EXCLUDED.version
        """,
        nativeQuery = true,
    )
    fun upsertIfNewer(
        @Param("id") id: UUID,
        @Param("username") username: String,
        @Param("firstName") firstName: String,
        @Param("lastName") lastName: String,
        @Param("version") version: Long,
        @Param("deleted") deleted: Boolean,
    ): Int
}
