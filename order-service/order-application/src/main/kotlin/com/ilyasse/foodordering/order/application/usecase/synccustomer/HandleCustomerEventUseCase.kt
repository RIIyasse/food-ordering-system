package com.ilyasse.foodordering.order.application.usecase.synccustomer

import com.ilyasse.foodordering.order.application.usecase.synccustomer.dto.CustomerSnapshot

/**
 * Input port: the customer events of customer-service, which keep order-service's copy of the customers up to date
 * (see docs/adr/0001-sync-customer-data.md). Kafka delivers at least once, and a retried event can come after a newer
 * one: both methods change the copy only when the event's version is newer than the copy's.
 */
interface HandleCustomerEventUseCase {
    /** The customer was created or updated: insert it, or replace an older copy. */
    fun customerSaved(customerSnapshot: CustomerSnapshot)

    /**
     * The customer was deleted: mark the copy deleted, so no new order can be placed for it. The row stays, so an
     * older event arriving later cannot create the customer again.
     */
    fun customerDeleted(customerSnapshot: CustomerSnapshot)
}
