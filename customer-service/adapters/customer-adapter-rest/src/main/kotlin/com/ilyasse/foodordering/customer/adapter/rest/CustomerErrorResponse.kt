package com.ilyasse.foodordering.customer.adapter.rest

import com.ilyasse.foodordering.application.handler.ErrorDTO
import com.ilyasse.foodordering.customer.application.error.CustomerError
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity

/** The HTTP status of each customer error: the one place that decides it. */
fun CustomerError.httpStatus(): HttpStatus = when (this) {
    is CustomerError.CustomerNotFound -> HttpStatus.NOT_FOUND
}

/** The error as an HTTP response: its status, and an [ErrorDTO] with the error's message. */
fun CustomerError.toResponseEntity(): ResponseEntity<ErrorDTO> {
    val status = httpStatus()
    return ResponseEntity.status(status).body(ErrorDTO(reason = status.reasonPhrase, message = message))
}
