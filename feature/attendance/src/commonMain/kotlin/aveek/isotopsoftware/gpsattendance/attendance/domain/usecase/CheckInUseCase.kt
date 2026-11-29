package aveek.isotopsoftware.gpsattendance.attendance.domain.usecase

import aveek.isotopsoftware.gpsattendance.attendance.domain.GeoDistance
import aveek.isotopsoftware.gpsattendance.attendance.domain.model.AttendanceRecord
import aveek.isotopsoftware.gpsattendance.attendance.domain.model.CheckInError
import aveek.isotopsoftware.gpsattendance.core.location.LocationError
import aveek.isotopsoftware.gpsattendance.attendance.domain.repository.AttendanceRepository
import aveek.isotopsoftware.gpsattendance.core.location.LocationProvider
import aveek.isotopsoftware.gpsattendance.attendance.domain.repository.OfficeRepository
import aveek.isotopsoftware.gpsattendance.core.result.AppResult
import aveek.isotopsoftware.gpsattendance.core.session.SessionStore
import aveek.isotopsoftware.gpsattendance.core.time.AppClock
import aveek.isotopsoftware.gpsattendance.core.time.epochMillisToLocalDateTime
import kotlinx.coroutines.flow.first
import kotlinx.datetime.TimeZone

/** Accuracy this poor only comes from approximate (reduced-accuracy) location. */
private const val APPROXIMATE_LOCATION_ACCURACY_METERS = 1_000.0

/**
 * Records attendance for the signed-in employee. It only counts when they are within the
 * office radius, from a genuine (not mocked) device location, and once per local day.
 */
class CheckInUseCase(
    private val sessionStore: SessionStore,
    private val officeRepository: OfficeRepository,
    private val locationProvider: LocationProvider,
    private val attendanceRepository: AttendanceRepository,
    private val clock: AppClock,
    private val timeZone: TimeZone = TimeZone.currentSystemDefault(),
) {
    suspend operator fun invoke(): AppResult<AttendanceRecord, CheckInError> {
        val user = sessionStore.currentUser.value
            ?: return AppResult.Failure(CheckInError.NotSignedIn)

        // Check this first, so a second tap never triggers a location request
        val now = clock.nowMillis()
        val today = epochMillisToLocalDateTime(now, timeZone).date
        val alreadyCheckedIn = attendanceRepository.records(user.id).first().any {
            epochMillisToLocalDateTime(it.checkedInAtMillis, timeZone).date == today
        }
        if (alreadyCheckedIn) return AppResult.Failure(CheckInError.AlreadyCheckedInToday)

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
        // Kilometre-level accuracy means the user only allows approximate location (iOS
        // "Precise: Off"), which moving around won't fix.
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

        val distance = GeoDistance.metersBetween(fix.point, office.location)
        if (distance > office.radiusMeters) {
            return AppResult.Failure(CheckInError.OutsideOffice(distance, office.radiusMeters))
        }

        val record = AttendanceRecord(
            id = "${user.id}-$now",
            userId = user.id,
            officeName = office.name,
            checkedInAtMillis = now,
            distanceMeters = distance,
        )
        attendanceRepository.save(record)
        return AppResult.Success(record)
    }
}
