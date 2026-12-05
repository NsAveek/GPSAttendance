package aveek.isotopsoftware.gpsattendance.core.api

/** The API's paths, shared by the app and the server so they can't drift apart. */
object ApiRoutes {
    const val HEALTH = "/health"

    private const val V1 = "/v1"
    const val REGISTER = "$V1/auth/register"
    const val LOGIN = "$V1/auth/login"
    const val REFRESH = "$V1/auth/refresh"
    const val LOGOUT = "$V1/auth/logout"
    const val ME = "$V1/me"
}
