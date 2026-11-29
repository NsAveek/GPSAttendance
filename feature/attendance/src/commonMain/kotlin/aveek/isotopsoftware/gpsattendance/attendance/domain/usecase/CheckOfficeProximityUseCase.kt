package aveek.isotopsoftware.gpsattendance.attendance.domain.usecase

import aveek.isotopsoftware.gpsattendance.attendance.domain.GeoDistance
import aveek.isotopsoftware.gpsattendance.attendance.domain.model.AttendanceError
import aveek.isotopsoftware.gpsattendance.attendance.domain.model.Office
import aveek.isotopsoftware.gpsattendance.attendance.domain.repository.OfficeRepository
import aveek.isotopsoftware.gpsattendance.core.location.LocationFix
import aveek.isotopsoftware.gpsattendance.core.result.AppResult
import aveek.isotopsoftware.gpsattendance.core.session.SessionStore
import kotlinx.coroutines.flow.first

/** Accuracy this poor usually means only approximate (reduced-accuracy) location is allowed. */
private const val APPROXIMATE_LOCATION_ACCURACY_METERS = 1_000.0

/** Where the signed-in employee is relative to the office they chose. */
data class OfficeProximity(
    val office: Office,
    val distanceMeters: Double,
    val fix: LocationFix,
) {
    val isWithinRadius: Boolean get() = distanceMeters <= office.radiusMeters
}

/**
 * Takes one genuine, precise-enough location fix and measures the distance to the employee's
 * chosen office. Used by Home to light up when the employee arrives, and by [CheckInUseCase] so
 * both apply exactly the same location rules.
 */
class CheckOfficeProximityUseCase(
    private val sessionStore: SessionStore,
    private val officeRepository: OfficeRepository,
    private val readDeviceLocation: ReadDeviceLocationUseCase,
) {
    suspend operator fun invoke(): AppResult<OfficeProximity, AttendanceError> {
        val user = sessionStore.currentUser.value
            ?: return AppResult.Failure(AttendanceError.NotSignedIn)
        // Checked before the location, so nothing asks for GPS until an office is chosen
        val office = officeRepository.selectedOffice(user.id).first()
            ?: return AppResult.Failure(AttendanceError.NoOfficeSelected)

        val fix = when (val result = readDeviceLocation()) {
            is AppResult.Success -> result.value
            is AppResult.Failure -> return result
        }

        // A fix that could be off by more than the radius can't tell inside from outside.
        // Kilometre-level accuracy usually means approximate-only location (iOS "Precise: Off"),
        // which moving around won't fix.
        val accuracy = fix.accuracyMeters
        if (accuracy != null && accuracy > office.radiusMeters) {
            return AppResult.Failure(
                if (accuracy >= APPROXIMATE_LOCATION_ACCURACY_METERS) {
                    AttendanceError.PreciseLocationRequired
                } else {
                    AttendanceError.LocationTooImprecise(accuracy, office.radiusMeters)
                }
            )
        }

        return AppResult.Success(OfficeProximity(office, GeoDistance.metersBetween(fix.point, office.location), fix))
    }
}
