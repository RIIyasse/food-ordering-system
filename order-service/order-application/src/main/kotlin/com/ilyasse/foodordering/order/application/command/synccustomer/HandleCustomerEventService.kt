package com.ilyasse.foodordering.order.application.command.synccustomer

import com.ilyasse.foodordering.common.domain.valueobject.CustomerId
import com.ilyasse.foodordering.order.application.port.CustomerRepository

import com.ilyasse.foodordering.order.domain.Customer
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
internal class HandleCustomerEventService(
    private val customerRepository: CustomerRepository,
) : HandleCustomerEventUseCase {

    private val logger = LoggerFactory.getLogger(javaClass)

    @Transactional
    override fun customerSaved(customerSnapshot: CustomerSnapshot) {
        val saved = customerRepository.saveIfNewer(customerSnapshot.toCustomer(), customerSnapshot.version)
        log(saved, "saved", customerSnapshot)
    }

    @Transactional
    override fun customerDeleted(customerSnapshot: CustomerSnapshot) {
        val deleted = customerRepository.deleteIfNewer(customerSnapshot.toCustomer(), customerSnapshot.version)
        log(deleted, "deleted", customerSnapshot)
    }

    private fun CustomerSnapshot.toCustomer() = Customer(CustomerId(customerId), username, firstName, lastName)

    private fun log(changed: Boolean, change: String, customerSnapshot: CustomerSnapshot) {
        if (changed) {
            logger.info("Customer with id {} {} at version {}", customerSnapshot.customerId, change, customerSnapshot.version)
        } else {
            logger.info("Customer with id {}: version {} is not newer than the copy, event ignored",
                customerSnapshot.customerId, customerSnapshot.version)
        }
    }
}
