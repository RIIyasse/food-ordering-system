package com.ilyasse.foodordering.payment.application.exception

import com.ilyasse.foodordering.common.domain.exception.DomainException

class PaymentApplicationServiceException(message: String, cause: Throwable? = null) : DomainException(message, cause)
