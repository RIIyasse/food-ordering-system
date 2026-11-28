package com.ilyasse.foodordering.saga

object SagaConstants {
    /** Name of the order processing saga, stored as the `type` of its outbox messages. */
    const val ORDER_SAGA_NAME = "OrderProcessingSaga"
}
