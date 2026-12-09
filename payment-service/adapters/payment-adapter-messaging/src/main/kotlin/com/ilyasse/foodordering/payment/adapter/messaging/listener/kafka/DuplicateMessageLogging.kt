package com.ilyasse.foodordering.payment.adapter.messaging.listener.kafka

import org.slf4j.Logger
import org.springframework.dao.DataAccessException
import org.springframework.dao.OptimisticLockingFailureException
import java.sql.SQLException
import java.util.UUID

/** SQLSTATE of a unique constraint violation (PostgreSQL's PSQLState.UNIQUE_VIOLATION). */
private const val UNIQUE_VIOLATION_SQL_STATE = "23505"

/**
 * Handles a [DataAccessException] thrown while a payment request is processed.
 *
 * A message delivered twice and processed concurrently makes the losing transaction fail on a unique index (order_outbox's
 * (type, saga_id, payment_status, outbox_status), or order_saga's (type, saga_id, payment_status)) or on a `@Version`. The other transaction already handled the message, so it is logged
 * and skipped.
 *
 * Only these two failures are skipped. Spring translates every constraint violation (NOT NULL, foreign key, ...)
 * into the same DataIntegrityViolationException, so the unique violation is recognised by the SQL state of the
 * root cause. Any other DataAccessException is a real problem (a bug, the database down, ...): it is rethrown
 * as is, so the Kafka error handler retries the message instead of the listener dropping it.
 */
internal fun Logger.logDuplicateOrRethrow(e: DataAccessException, listener: String, orderId: UUID) {
    val reason = when {
        (e.rootCause as? SQLException)?.sqlState == UNIQUE_VIOLATION_SQL_STATE -> "Unique constraint violation"
        e is OptimisticLockingFailureException -> "Optimistic locking failure"
        else -> throw e
    }
    error("{} in {} for order id: {}, the message was already processed", reason, listener, orderId, e)
}
