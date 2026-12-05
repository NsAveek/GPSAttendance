package aveek.isotopsoftware.gpsattendance.server.http

import aveek.isotopsoftware.gpsattendance.core.api.ApiRoutes
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import kotlinx.serialization.Serializable

@Serializable
data class HealthResponse(val status: String)

/** For Render's health check and uptime pings. Doesn't touch the database, so it stays cheap. */
fun Route.healthRoutes() {
    get(ApiRoutes.HEALTH) {
        call.respond(HealthResponse(status = "ok"))
    }
}
