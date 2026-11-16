package com.ilyasse.foodordering.common.domain.ddd

/**
 * Entry point of a consistency boundary. Outside code only holds references to the root,
 * and every change to the aggregate goes through the root's methods.
 *
 * @param ID the aggregate's id type
 */
abstract class AggregateRoot<ID : Identifier<*>>(id: ID) : DDDEntity<ID>(id) {
}