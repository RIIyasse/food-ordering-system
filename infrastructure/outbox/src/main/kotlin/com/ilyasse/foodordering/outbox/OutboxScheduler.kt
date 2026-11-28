package com.ilyasse.foodordering.outbox

/** A job that runs on a schedule and processes the messages of an outbox table. */
interface OutboxScheduler {
    fun processOutboxMessage()
}
