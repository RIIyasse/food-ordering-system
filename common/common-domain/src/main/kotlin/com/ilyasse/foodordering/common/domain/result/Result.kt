package com.ilyasse.foodordering.common.domain.result

/**
 * The outcome of an operation that can fail in an expected way: [Ok] with a value, or [Err] with an error the caller
 * must handle. Expected failures (a customer not found, the database down, ...) are returned, not thrown, so the
 * compiler makes every caller deal with them. Bugs are still exceptions.
 *
 * Not kotlin.Result: that one only carries a Throwable as its error.
 */
sealed interface Result<out T, out E> {

    data class Ok<out T>(val value: T) : Result<T, Nothing>

    data class Err<out E>(val error: E) : Result<Nothing, E>
}

/** Turns both outcomes into one value, e.g. an HTTP response. */
inline fun <T, E, R> Result<T, E>.fold(onOk: (T) -> R, onErr: (E) -> R): R = when (this) {
    is Result.Ok -> onOk(value)
    is Result.Err -> onErr(error)
}

/** Transforms the value of an [Result.Ok]; an [Result.Err] goes through unchanged. */
inline fun <T, E, R> Result<T, E>.map(transform: (T) -> R): Result<R, E> = when (this) {
    is Result.Ok -> Result.Ok(transform(value))
    is Result.Err -> this
}
