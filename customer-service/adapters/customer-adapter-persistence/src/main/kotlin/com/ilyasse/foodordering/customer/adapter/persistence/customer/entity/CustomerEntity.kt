package com.ilyasse.foodordering.customer.adapter.persistence.customer.entity

import com.ilyasse.foodordering.customer.adapter.persistence.BaseEntity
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
) : BaseEntity<UUID>() {

    override fun entityId(): UUID = id
}
