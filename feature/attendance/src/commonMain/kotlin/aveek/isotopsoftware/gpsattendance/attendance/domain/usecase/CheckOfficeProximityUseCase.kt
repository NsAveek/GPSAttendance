package aveek.isotopsoftware.gpsattendance.attendance.domain.usecase

import aveek.isotopsoftware.gpsattendance.attendance.domain.GeoDistance
import aveek.isotopsoftware.gpsattendance.attendance.domain.model.CheckInError
import aveek.isotopsoftware.gpsattendance.attendance.domain.model.Office
import aveek.isotopsoftware.gpsattendance.attendance.domain.repository.OfficeRepository
import aveek.isotopsoftware.gpsattendance.core.location.LocationError
import aveek.isotopsoftware.gpsattendance.core.location.LocationProvider
import aveek.isotopsoftware.gpsattendance.core.result.AppResult
import aveek.isotopsoftware.gpsattendance.core.session.SessionStore

/** Accuracy this poor usually means only approximate (reduced-accuracy) location is allowed. */
private const val APPROXIMATE_LOCATION_ACCURACY_METERS = 1_000.0

/** Where the signed-in employee is relative to their office. */
data class OfficeProximity(val office: Office, val distanceMeters: Double) {
    val isWithinRadius: Boolean get() = distanceMeters <= office.radiusMeters
}

/**
 * Takes one genuine, precise-enough location fix and measures the distance to the employee's
 * office. Used by Home to light up when the employee arrives, and by [CheckInUseCase] so both
 * apply exactly the same location rules.
 */
class CheckOfficeProximityUseCase(
    private val sessionStore: SessionStore,
    private val officeRepository: OfficeRepository,
    private val locationProvider: LocationProvider,
) {
    suspend operator fun invoke(): AppResult<OfficeProximity, CheckInError> {
        val user = sessionStore.currentUser.value
            ?: return AppResult.Failure(CheckInError.NotSignedIn)
        val office = officeRepository.assignedOffice(user.id)

        val fix = when (val result = locationProvider.currentLocation()) {
            is AppResult.Success -> result.value
            is AppResult.Failure -> return AppResult.Failure(
                when (result.error) {
                    LocationError.PermissionDenied -> CheckInError.LocationPermissionDenied
                    LocationError.ApproximateOnly -> CheckInError.PreciseLocationRequired
                    LocationError.ServicesDisabled -> CheckInError.LocationServicesOff
                    LocationError.Unavailable -> CheckInError.LocationUnavailable
                }
            )
        }

        // A faked position can't prove the employee is at the office
        if (fix.isSimulated) return AppResult.Failure(CheckInError.MockLocationDetected)

        // A fix that could be off by more than the radius can't tell inside from outside.
        // Kilometre-level accuracy usually means approximate-only location (iOS "Precise: Off"),
        // which moving around won't fix.
        val accuracy = fix.accuracyMeters
        if (accuracy != null && accuracy > office.radiusMeters) {
            return AppResult.Failure(
                if (accuracy >= APPROXIMATE_LOCATION_ACCURACY_METERS) {
                    CheckInError.PreciseLocationRequired
                } else {
                    CheckInError.LocationTooImprecise(accuracy, office.radiusMeters)
                }
            )
        }

        return AppResult.Success(OfficeProximity(office, GeoDistance.metersBetween(fix.point, office.location)))
    }
}
