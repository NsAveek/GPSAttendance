package aveek.isotopsoftware.gpsattendance.core.location

import aveek.isotopsoftware.gpsattendance.core.result.AppError
import aveek.isotopsoftware.gpsattendance.core.result.AppResult

data class GeoPoint(val latitude: Double, val longitude: Double)

sealed interface LocationError : AppError {
    /** The user hasn't allowed location access. */
    data object PermissionDenied : LocationError

    /** Only approximate location is allowed, or the fix is too imprecise to judge 100 m. */
    data object PreciseLocationRequired : LocationError

    /** Location services are turned off on the device. */
    data object ServicesDisabled : LocationError

    /** The position comes from a mock-location / fake-GPS app or a simulator. */
    data object MockLocation : LocationError

    /** No fix in time (indoors, no signal) or the system reported an error. */
    data object Unavailable : LocationError
}

/** The device's current position (one fix). Android: fused location; iOS: CoreLocation. */
interface LocationProvider {
    suspend fun currentLocation(): AppResult<GeoPoint, LocationError>
}

/** Fixes less accurate than this can't reliably tell inside from outside a 100 m radius. */
const val MAX_ACCEPTED_ACCURACY_METERS = 150.0

/** How long to wait for a fix before giving up. */
const val LOCATION_TIMEOUT_MILLIS = 15_000L
