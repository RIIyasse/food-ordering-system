package com.ilyasse.foodordering.outbox

/** Where an outbox message is in its trip to the message bus. */
enum class OutboxStatus { STARTED, COMPLETED, FAILED }
