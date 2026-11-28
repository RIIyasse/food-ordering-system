package com.ilyasse.foodordering.restaurant.adapter.persistence

import org.hibernate.proxy.HibernateProxy

/**
 * Identity-based equals/hashCode for JPA entities: two entities are equal when they are of the same entity class
 * and have the same id. Data classes or field-by-field equality must not be used on entities: they compare lazy
 * associations (triggering queries) and change hashCode when a field changes, which breaks Sets and Maps.
 *
 * [entityId] is a function, not a property, so Hibernate (field access, driven by the @Id fields of the subclass)
 * never sees it as a persistent attribute. It also fits entities with a composite id (@IdClass).
 */
abstract class BaseEntity<ID : Any> {

    protected abstract fun entityId(): ID?

    final override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is BaseEntity<*>) return false
        // A lazy proxy is a generated subclass: compare the real entity classes, not javaClass.
        if (effectiveClass(this) != effectiveClass(other)) return false
        val id = entityId()
        // Two entities without an id yet are different objects, not equal ones.
        return id != null && id == other.entityId()
    }

    // Ids are assigned by the domain before the entity is saved, so the hashCode never changes once in a Set.
    final override fun hashCode(): Int = entityId()?.hashCode() ?: effectiveClass(this).hashCode()

    override fun toString(): String = "${effectiveClass(this).simpleName}(id=${entityId()})"

    private companion object {
        // Read the class from the proxy without initializing it (Hibernate.getClass would load it from the database).
        fun effectiveClass(entity: Any): Class<*> =
            if (entity is HibernateProxy) entity.hibernateLazyInitializer.persistentClass else entity.javaClass
    }
}
