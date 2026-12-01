package aveek.isotopsoftware.gpsattendance.core.location

/** A circle around a place, watched by the operating system. */
data class GeoRegion(val id: String, val center: GeoPoint, val radiusMeters: Double)

enum class RegionTransition { ENTERED, EXITED }

/** Why the region couldn't be watched in the background. */
enum class GeofenceProblem {
    /** Needs "Allow all the time" (Android) / "Always" (iOS) location access. */
    BACKGROUND_PERMISSION_MISSING,

    /** Location is off, or the system refused to watch the region. */
    UNAVAILABLE,
}

/**
 * Watches one region with the OS (Android geofencing, iOS region monitoring), so leaving and
 * entering are noticed even while the app is closed. Transitions go to [GeofenceTransitionHandler].
 * The monitor only reports facts; what a transition means is decided by the feature.
 */
interface GeofenceMonitor {
    /** True when the app may watch regions while it isn't in use. */
    fun hasBackgroundPermission(): Boolean

    /** Starts (or replaces) watching [region]. Returns null on success. */
    suspend fun start(region: GeoRegion): GeofenceProblem?

    /** Stops watching. Safe to call when nothing is watched. */
    suspend fun stop()
}

/** Receives region transitions from the platform, also when the OS starts the app for one. */
interface GeofenceTransitionHandler {
    suspend fun onTransition(regionId: String, transition: RegionTransition, atMillis: Long)
}
