package aveek.isotopsoftware.gpsattendance.attendance.domain.usecase

import aveek.isotopsoftware.gpsattendance.attendance.domain.model.AttendanceRecord
import aveek.isotopsoftware.gpsattendance.attendance.domain.model.CheckInError
import aveek.isotopsoftware.gpsattendance.attendance.domain.repository.AttendanceRepository
import aveek.isotopsoftware.gpsattendance.core.result.AppResult
import aveek.isotopsoftware.gpsattendance.core.session.SessionStore
import aveek.isotopsoftware.gpsattendance.core.time.AppClock
import aveek.isotopsoftware.gpsattendance.core.time.epochMillisToLocalDateTime
import kotlinx.coroutines.flow.first
import kotlinx.datetime.TimeZone

/**
 * Records attendance for the signed-in employee. It only counts when they are within the
 * office radius, from a genuine (not mocked) device location, and once per local day.
 * The location is always checked again here, at the moment of the check-in.
 */
class CheckInUseCase(
    private val sessionStore: SessionStore,
    private val attendanceRepository: AttendanceRepository,
    private val checkOfficeProximity: CheckOfficeProximityUseCase,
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

        val proximity = when (val result = checkOfficeProximity()) {
            is AppResult.Success -> result.value
            is AppResult.Failure -> return AppResult.Failure(result.error)
        }
        if (!proximity.isWithinRadius) {
            return AppResult.Failure(
                CheckInError.OutsideOffice(proximity.distanceMeters, proximity.office.radiusMeters)
            )
        }

        val record = AttendanceRecord(
            id = "${user.id}-$now",
            userId = user.id,
            officeName = proximity.office.name,
            checkedInAtMillis = now,
            distanceMeters = proximity.distanceMeters,
        )
        attendanceRepository.save(record)
        return AppResult.Success(record)
    }
}
