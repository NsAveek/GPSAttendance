package aveek.isotopsoftware.gpsattendance.attendance.domain.model

/**
 * Which device locations count for attendance.
 *
 * @property allowSimulatedLocation accept locations the platform marks as simulated. Only for
 * running in the iOS Simulator, which marks every location as simulated; never in a release build.
 */
data class LocationPolicy(val allowSimulatedLocation: Boolean = false)
