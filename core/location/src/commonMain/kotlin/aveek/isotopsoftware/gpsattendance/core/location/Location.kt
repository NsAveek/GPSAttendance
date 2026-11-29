package aveek.isotopsoftware.gpsattendance.core.location

import aveek.isotopsoftware.gpsattendance.core.result.AppError
import aveek.isotopsoftware.gpsattendance.core.result.AppResult

data class GeoPoint(val latitude: Double, val longitude: Double)

/**
 * One position as the device reported it. The provider only reports facts; whether a fix is
 * good enough (accuracy, simulated) is decided by the feature that uses it. Providers never
 * emit a fix whose coordinate the platform marks as invalid; that is [LocationError.Unavailable].
 */
data class LocationFix(
    val point: GeoPoint,
    /** Estimated error radius in metres, or null when the platform doesn't say. */
    val accuracyMeters: Double?,
    /** True when the position comes from a mock-location app or a simulator. */
    val isSimulated: Boolean,
)

sealed interface LocationError : AppError {
    /** The user hasn't allowed location access. */
    data object PermissionDenied : LocationError

    /** Only approximate location is allowed for this app. */
    data object ApproximateOnly : LocationError

    /** Location services are turned off on the device. */
    data object ServicesDisabled : LocationError

    /** No fix in time (indoors, no signal) or the system reported an error. */
    data object Unavailable : LocationError
}

/** The device's current position (one fix). Android: fused location; iOS: CoreLocation. */
interface LocationProvider {
    suspend fun currentLocation(): AppResult<LocationFix, LocationError>
}

/** How long to wait for a fix before giving up. */
const val LOCATION_TIMEOUT_MILLIS = 15_000L
