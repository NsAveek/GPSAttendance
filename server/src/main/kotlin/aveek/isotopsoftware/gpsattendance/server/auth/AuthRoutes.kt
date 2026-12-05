package aveek.isotopsoftware.gpsattendance.server.auth

import aveek.isotopsoftware.gpsattendance.core.api.ApiErrorCode
import aveek.isotopsoftware.gpsattendance.core.api.ApiRoutes
import aveek.isotopsoftware.gpsattendance.core.api.LoginRequest
import aveek.isotopsoftware.gpsattendance.core.api.RefreshRequest
import aveek.isotopsoftware.gpsattendance.core.api.RegisterRequest
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.plugins.ratelimit.RateLimitName
import io.ktor.server.plugins.ratelimit.rateLimit
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post

/** Limits password and invite-code guessing: a few attempts a minute per address. */
val AUTH_RATE_LIMIT = RateLimitName("auth")

fun Route.authRoutes(auth: AuthService) {
    rateLimit(AUTH_RATE_LIMIT) {
        post(ApiRoutes.REGISTER) {
            call.respond(HttpStatusCode.Created, auth.register(call.receive<RegisterRequest>()))
        }
        post(ApiRoutes.LOGIN) {
            call.respond(auth.login(call.receive<LoginRequest>()))
        }
        post(ApiRoutes.REFRESH) {
            call.respond(auth.refresh(call.receive<RefreshRequest>()))
        }
    }
    post(ApiRoutes.LOGOUT) {
        auth.logout(call.bearerToken())
        call.respond(HttpStatusCode.NoContent)
    }
    get(ApiRoutes.ME) {
        call.respond(auth.me(call.bearerToken()))
    }
}

private fun ApplicationCall.bearerToken(): String {
    val header = request.headers[HttpHeaders.Authorization].orEmpty()
    val token = header.takeIf { it.startsWith("Bearer ", ignoreCase = true) }?.substring(7)?.trim()
    return token?.takeIf { it.isNotEmpty() }
        ?: throw AuthFailure(ApiErrorCode.SESSION_EXPIRED, "Sign in to continue.")
}
