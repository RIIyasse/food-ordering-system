package com.ilyasse.foodordering.application.handler

import jakarta.validation.ConstraintViolationException
import jakarta.validation.ValidationException
import com.ilyasse.foodordering.application.log.Loggable
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.servlet.resource.NoResourceFoundException

abstract class GlobalExceptionHandler : Loggable {

    // Anything not handled elsewhere is a bug or an outage: log it with its stack trace, but hide the details from the client.
    @ExceptionHandler(Exception::class)
    @ResponseStatus(HttpStatus.INTERNAL_SERVER_ERROR)
    fun handleException(exception: Exception): ErrorDTO {
        logger.error(exception.message, exception)
        return ErrorDTO(
            reason = HttpStatus.INTERNAL_SERVER_ERROR.reasonPhrase,
            message = "Unexpected error!",
        )
    }

    // No controller or resource for the URL (a typo, a scanner, an Actuator endpoint left off the web): a 404, not a
    // 500, and nothing to log at ERROR.
    @ExceptionHandler(NoResourceFoundException::class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    fun handleNoResourceFoundException(exception: NoResourceFoundException): ErrorDTO {
        logger.debug(exception.message)
        return ErrorDTO(
            reason = HttpStatus.NOT_FOUND.reasonPhrase,
            message = "No resource at this URL",
        )
    }

    // Invalid input from the client: WARN, no stack trace.
    @ExceptionHandler(ValidationException::class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    fun handleValidationException(validationException: ValidationException): ErrorDTO {
        val message = when (validationException) {
            is ConstraintViolationException -> validationException.constraintViolations.joinToString("--") { it.message }
            else -> validationException.message ?: HttpStatus.BAD_REQUEST.reasonPhrase
        }
        logger.warn(message)
        return ErrorDTO(
            reason = HttpStatus.BAD_REQUEST.reasonPhrase,
            message = message,
        )
    }
}
