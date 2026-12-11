package com.ilyasse.foodordering.restaurant.application

import com.ilyasse.foodordering.common.domain.exception.DomainException

class RestaurantApplicationServiceException(message: String, cause: Throwable? = null) : DomainException(message, cause)
