package com.ilyasse.foodordering.order.application.usecase.synccustomer

import com.ilyasse.foodordering.common.domain.valueobject.CustomerId
import com.ilyasse.foodordering.order.application.port.output.persistence.CustomerRepository
import com.ilyasse.foodordering.order.application.usecase.synccustomer.dto.CustomerSnapshot
import com.ilyasse.foodordering.order.domain.entity.Customer
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.util.UUID

@Service
internal class HandleCustomerEventService(
    private val customerRepository: CustomerRepository,
) : HandleCustomerEventUseCase {

    private val logger = LoggerFactory.getLogger(javaClass)

    @Transactional
    override fun customerSaved(customerSnapshot: CustomerSnapshot) {
        with(customerSnapshot) {
            customerRepository.save(Customer(CustomerId(customerId), username, firstName, lastName))
        }
        logger.info("Customer with id {} saved", customerSnapshot.customerId)
    }

    @Transactional
    override fun customerDeleted(customerId: UUID) {
        customerRepository.delete(CustomerId(customerId))
        logger.info("Customer with id {} deleted", customerId)
    }
}
