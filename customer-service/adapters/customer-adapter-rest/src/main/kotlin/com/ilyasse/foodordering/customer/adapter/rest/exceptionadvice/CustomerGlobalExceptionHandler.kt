package com.ilyasse.foodordering.customer.adapter.rest.exceptionadvice

import com.ilyasse.foodordering.application.handler.ErrorDTO
import com.ilyasse.foodordering.application.handler.GlobalExceptionHandler
import com.ilyasse.foodordering.customer.domain.exception.CustomerDomainException
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestControllerAdvice

/**
 * What is still thrown: invalid input (bean validation, and the domain's own check of the names), technical failures
 * (the database down, ...) and bugs. A customer not found is an expected failure: the use cases return it as a Result.
 */
@RestControllerAdvice
class CustomerGlobalExceptionHandler : GlobalExceptionHandler() {

    @ExceptionHandler(CustomerDomainException::class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    fun handleCustomerDomainException(exception: CustomerDomainException): ErrorDTO {
        logger.error(exception.message)
        return ErrorDTO(
            reason = HttpStatus.BAD_REQUEST.reasonPhrase,
            message = exception.message ?: HttpStatus.BAD_REQUEST.reasonPhrase,
        )
    }
}
