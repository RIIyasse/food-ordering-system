package com.ilyasse.foodordering.order.adapter.persistence.customer.entity

import com.ilyasse.foodordering.order.adapter.persistence.BaseEntity
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.util.UUID

@Table(name = "customers")
@Entity
class CustomerEntity(
    @Id
    var id: UUID,
    var username: String,
    var firstName: String,
    var lastName: String,
    // The version of customer-service's last change kept here: older events are ignored (see CustomerJpaRepository).
    var version: Long,
    // A deleted customer stays as a row, so a late event cannot create it again; findCustomer skips it.
    var deleted: Boolean,
) : BaseEntity<UUID>() {

    override fun entityId(): UUID = id
}
