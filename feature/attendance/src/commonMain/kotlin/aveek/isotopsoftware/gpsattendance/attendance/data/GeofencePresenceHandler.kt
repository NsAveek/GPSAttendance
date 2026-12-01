package aveek.isotopsoftware.gpsattendance.attendance.data

import aveek.isotopsoftware.gpsattendance.attendance.domain.usecase.RecordPresenceChangeUseCase
import aveek.isotopsoftware.gpsattendance.attendance.domain.usecase.SyncPresenceTrackingUseCase
import aveek.isotopsoftware.gpsattendance.core.location.GeofenceTransitionHandler
import aveek.isotopsoftware.gpsattendance.core.location.RegionTransition

/**
 * Connects the platform geofence to attendance: records the change, then makes sure the fence
 * is still wanted (a transition after check-out or from yesterday stops it).
 */
class GeofencePresenceHandler(
    private val recordPresenceChange: RecordPresenceChangeUseCase,
    private val syncPresenceTracking: SyncPresenceTrackingUseCase,
) : GeofenceTransitionHandler {
    override suspend fun onTransition(regionId: String, transition: RegionTransition, atMillis: Long) {
        recordPresenceChange(regionId, transition, atMillis)
        syncPresenceTracking()
    }
}
