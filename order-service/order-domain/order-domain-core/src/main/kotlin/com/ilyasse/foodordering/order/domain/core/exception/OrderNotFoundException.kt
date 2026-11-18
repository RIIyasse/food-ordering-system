package com.ilyasse.foodordering.order.domain.core.exception

import com.ilyasse.foodordering.common.domain.exception.DomainException

class OrderNotFoundException(message: String, cause: Throwable? = null) : DomainException(message, cause) {
}