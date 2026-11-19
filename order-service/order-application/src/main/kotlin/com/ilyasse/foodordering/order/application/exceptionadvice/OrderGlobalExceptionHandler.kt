package com.ilyasse.foodordering.order.application.exceptionadvice

import com.ilyasse.foodordering.application.handler.ErrorDTO
import com.ilyasse.foodordering.application.handler.GlobalExceptionHandler
import com.ilyasse.foodordering.order.domain.core.exception.OrderDomainException
import com.ilyasse.foodordering.order.domain.core.exception.OrderNotFoundException
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestControllerAdvice

@RestControllerAdvice
class OrderGlobalExceptionHandler : GlobalExceptionHandler() {

    @ExceptionHandler(OrderDomainException::class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    fun handleOrderDomainException(exception: OrderDomainException): ErrorDTO {
        logger.warn(exception.message)
        return ErrorDTO(
            reason = HttpStatus.BAD_REQUEST.reasonPhrase,
            message = exception.message ?: HttpStatus.BAD_REQUEST.reasonPhrase,
        )
    }

    @ExceptionHandler(OrderNotFoundException::class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    fun handleOrderNotFoundException(exception: OrderNotFoundException): ErrorDTO {
        logger.warn(exception.message)
        return ErrorDTO(
            reason = HttpStatus.NOT_FOUND.reasonPhrase,
            message = exception.message ?: HttpStatus.NOT_FOUND.reasonPhrase,
        )
    }
}
