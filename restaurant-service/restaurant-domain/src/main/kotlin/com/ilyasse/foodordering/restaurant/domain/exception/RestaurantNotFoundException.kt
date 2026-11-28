package com.ilyasse.foodordering.restaurant.domain.exception

import com.ilyasse.foodordering.common.domain.exception.DomainException

class RestaurantNotFoundException(message: String, cause: Throwable? = null) : DomainException(message, cause)
