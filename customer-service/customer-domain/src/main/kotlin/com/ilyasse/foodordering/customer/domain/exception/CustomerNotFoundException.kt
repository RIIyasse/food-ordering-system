package com.ilyasse.foodordering.customer.domain.exception

import com.ilyasse.foodordering.common.domain.exception.DomainException

class CustomerNotFoundException(message: String) : DomainException(message)
