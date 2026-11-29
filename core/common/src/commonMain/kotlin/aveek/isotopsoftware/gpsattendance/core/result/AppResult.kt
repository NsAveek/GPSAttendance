package aveek.isotopsoftware.gpsattendance.core.result

/** An expected, typed failure that a use case can return. Each feature defines its own errors. */
interface AppError

/**
 * Outcome of a use case: a value or a typed [AppError]. Use cases return this instead of
 * throwing or returning null, so callers must handle every failure explicitly.
 */
sealed interface AppResult<out T, out E : AppError> {
    data class Success<out T>(val value: T) : AppResult<T, Nothing>
    data class Failure<out E : AppError>(val error: E) : AppResult<Nothing, E>
}
