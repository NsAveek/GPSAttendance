package aveek.isotopsoftware.gpsattendance.attendance.presentation.background

import aveek.isotopsoftware.gpsattendance.attendance.domain.usecase.RecordPresenceChangeUseCase
import aveek.isotopsoftware.gpsattendance.attendance.domain.usecase.SyncPresenceTrackingUseCase
import aveek.isotopsoftware.gpsattendance.core.location.GeofenceTransitionHandler
import aveek.isotopsoftware.gpsattendance.core.location.RegionTransition

/**
 * Entry point for geofence events, which arrive from the OS without a screen (like a ViewModel
 * for the background): records the change, then makes sure the fence is still wanted.
 */
class GeofencePresenceHandler(
    private val recordPresenceChange: RecordPresenceChangeUseCase,
    private val syncPresenceTracking: SyncPresenceTrackingUseCase,
) : GeofenceTransitionHandler {
    override suspend fun onTransition(regionId: String, transition: RegionTransition, atMillis: Long) {
        // The result needs no follow-up here: a failure either means there's nothing to record
        // (after check-out, another day or office, signed out), so the fence shouldn't be running
        // and syncing stops it, or the backend was unreachable (BackendUnavailable), where the
        // end-of-day rule still closes the day correctly
        recordPresenceChange(regionId, transition, atMillis)
        syncPresenceTracking()
    }
}
