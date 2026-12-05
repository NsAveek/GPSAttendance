package aveek.isotopsoftware.gpsattendance.server.http

import aveek.isotopsoftware.gpsattendance.core.api.ApiErrorCode
import aveek.isotopsoftware.gpsattendance.core.api.ApiErrorResponse
import aveek.isotopsoftware.gpsattendance.core.api.ApiRoutes
import aveek.isotopsoftware.gpsattendance.server.auth.AUTH_RATE_LIMIT
import aveek.isotopsoftware.gpsattendance.server.auth.AuthFailure
import aveek.isotopsoftware.gpsattendance.server.auth.IdentityUnavailableException
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.application.log
import io.ktor.server.plugins.BadRequestException
import io.ktor.server.plugins.calllogging.CallLogging
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.plugins.forwardedheaders.XForwardedHeaders
import io.ktor.server.plugins.origin
import io.ktor.server.plugins.ratelimit.RateLimit
import io.ktor.server.plugins.statuspages.StatusPages
import io.ktor.server.request.path
import io.ktor.server.response.respond
import kotlinx.serialization.json.Json
import org.slf4j.event.Level
import kotlin.time.Duration.Companion.minutes

fun Application.installHttpPlugins() {
    // Render sits in front of the server: take the caller's address from X-Forwarded-For
    install(XForwardedHeaders)

    // Method, path and status only: never headers or bodies, which hold passwords and tokens
    install(CallLogging) {
        level = Level.INFO
        filter { call -> call.request.path() != ApiRoutes.HEALTH }
    }

    install(ContentNegotiation) {
        json(Json { ignoreUnknownKeys = true; explicitNulls = false })
    }

    install(RateLimit) {
        register(AUTH_RATE_LIMIT) {
            rateLimiter(limit = 10, refillPeriod = 1.minutes)
            requestKey { call -> call.request.origin.remoteHost }
        }
    }

    install(StatusPages) {
        exception<AuthFailure> { call, failure ->
            call.respond(failure.code.httpStatus(), ApiErrorResponse(failure.code, failure.message.orEmpty()))
        }
        exception<BadRequestException> { call, _ ->
            call.respond(
                HttpStatusCode.BadRequest,
                ApiErrorResponse(ApiErrorCode.INVALID_REQUEST, "The request couldn't be read."),
            )
        }
        exception<IdentityUnavailableException> { call, cause ->
            call.application.log.warn("Sign-in provider unavailable: ${cause.message}")
            call.respond(
                HttpStatusCode.ServiceUnavailable,
                ApiErrorResponse(ApiErrorCode.UNAVAILABLE, "Sign-in is unavailable right now. Try again in a moment."),
            )
        }
        exception<Throwable> { call, cause ->
            call.application.log.error("Unexpected error on ${call.request.path()}", cause)
            call.respond(
                HttpStatusCode.InternalServerError,
                ApiErrorResponse(ApiErrorCode.UNAVAILABLE, "Something went wrong. Try again in a moment."),
            )
        }
        status(HttpStatusCode.TooManyRequests) { call, status ->
            call.respond(status, ApiErrorResponse(ApiErrorCode.RATE_LIMITED, "Too many attempts. Wait a minute and try again."))
        }
    }
}

internal fun ApiErrorCode.httpStatus(): HttpStatusCode = when (this) {
    ApiErrorCode.INVALID_REQUEST, ApiErrorCode.INVALID_INVITE -> HttpStatusCode.BadRequest
    ApiErrorCode.EMAIL_TAKEN -> HttpStatusCode.Conflict
    ApiErrorCode.INVALID_CREDENTIALS, ApiErrorCode.SESSION_EXPIRED -> HttpStatusCode.Unauthorized
    ApiErrorCode.NO_MEMBERSHIP -> HttpStatusCode.Forbidden
    ApiErrorCode.RATE_LIMITED -> HttpStatusCode.TooManyRequests
    ApiErrorCode.UNAVAILABLE -> HttpStatusCode.ServiceUnavailable
}
