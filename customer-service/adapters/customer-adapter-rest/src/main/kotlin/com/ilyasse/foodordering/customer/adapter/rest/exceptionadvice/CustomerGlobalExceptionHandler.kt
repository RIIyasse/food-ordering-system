package com.ilyasse.foodordering.customer.adapter.rest.exceptionadvice

import com.ilyasse.foodordering.application.handler.ErrorDTO
import com.ilyasse.foodordering.application.handler.GlobalExceptionHandler
import com.ilyasse.foodordering.customer.domain.exception.CustomerDomainException
import com.ilyasse.foodordering.customer.domain.exception.CustomerNotFoundException
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestControllerAdvice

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

    @ExceptionHandler(CustomerNotFoundException::class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    fun handleCustomerNotFoundException(exception: CustomerNotFoundException): ErrorDTO {
        logger.error(exception.message)
        return ErrorDTO(
            reason = HttpStatus.NOT_FOUND.reasonPhrase,
            message = exception.message ?: HttpStatus.NOT_FOUND.reasonPhrase,
        )
    }
}
