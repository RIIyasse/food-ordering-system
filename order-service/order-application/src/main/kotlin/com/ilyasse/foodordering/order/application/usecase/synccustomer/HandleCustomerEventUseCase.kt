package com.ilyasse.foodordering.order.application.usecase.synccustomer

import com.ilyasse.foodordering.order.application.usecase.synccustomer.dto.CustomerSnapshot
import java.util.UUID

/**
 * Input port: the customer events of customer-service, which keep order-service's copy of the customers up to date
 * (see docs/adr/0001-sync-customer-data.md). Kafka delivers at least once, so both methods are idempotent.
 */
interface HandleCustomerEventUseCase {
    /** The customer was created or updated: insert it, or replace the copy order-service has. */
    fun customerSaved(customerSnapshot: CustomerSnapshot)

    /** The customer was deleted: forget it, so no new order can be placed for it. */
    fun customerDeleted(customerId: UUID)
}
