package com.ilyasse.foodordering.payment.domain.exception

import com.ilyasse.foodordering.common.domain.exception.DomainException

class PaymentNotFoundException(message: String, cause: Throwable? = null) : DomainException(message, cause)
