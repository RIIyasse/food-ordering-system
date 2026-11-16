package com.ilyasse.foodordering.common.domain.ddd

/**
 * An object defined by its identity rather than its attributes.
 *
 * Two entities are equal when they are of the same class and have the same id.
 * The id is required at construction: generate it in the application (UUID, ULID...)
 * rather than relying on the database, so an entity is never in a "no id yet" state.
 */
abstract class DDDEntity<ID: Identifier<*>> (open var id: ID) {

    final override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other == null || javaClass != other.javaClass) return false
        return id == (other as DDDEntity<*>).id
    }

    final override fun hashCode(): Int = id.hashCode()

    override fun toString(): String = "${javaClass.simpleName}(id=${id.value})"
}