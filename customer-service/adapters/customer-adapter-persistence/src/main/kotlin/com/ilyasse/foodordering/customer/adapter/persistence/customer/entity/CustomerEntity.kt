package com.ilyasse.foodordering.customer.adapter.persistence.customer.entity

import com.ilyasse.foodordering.customer.adapter.persistence.BaseEntity
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import jakarta.persistence.Version
import java.util.UUID

@Table(name = "customers")
@Entity
class CustomerEntity(
    @Id
    var id: UUID,
    var username: String,
    var firstName: String,
    var lastName: String,
    // Optimistic lock: a change made from a stale copy fails, so two changes never get the same version. The customer
    // events carry it (see CustomerEvent.customerVersion).
    @Version
    var version: Long,
) : BaseEntity<UUID>() {

    override fun entityId(): UUID = id
}
