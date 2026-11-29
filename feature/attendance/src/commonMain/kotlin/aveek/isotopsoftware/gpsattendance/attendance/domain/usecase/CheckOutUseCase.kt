package aveek.isotopsoftware.gpsattendance.attendance.domain.usecase

import aveek.isotopsoftware.gpsattendance.attendance.domain.GeoDistance
import aveek.isotopsoftware.gpsattendance.attendance.domain.model.AttendanceError
import aveek.isotopsoftware.gpsattendance.attendance.domain.model.AttendanceEvent
import aveek.isotopsoftware.gpsattendance.attendance.domain.model.AttendanceRecord
import aveek.isotopsoftware.gpsattendance.attendance.domain.model.CheckOutRequest
import aveek.isotopsoftware.gpsattendance.attendance.domain.recordOn
import aveek.isotopsoftware.gpsattendance.attendance.domain.repository.AttendanceRepository
import aveek.isotopsoftware.gpsattendance.core.result.AppResult
import aveek.isotopsoftware.gpsattendance.core.session.SessionStore
import aveek.isotopsoftware.gpsattendance.core.time.AppClock
import aveek.isotopsoftware.gpsattendance.core.time.epochMillisToLocalDateTime
import kotlinx.coroutines.flow.first
import kotlinx.datetime.TimeZone

/**
 * Checks the signed-in employee out of today's record and sends where they are to the backend.
 * Only today's check-in can be closed: at midnight the day resets, and a record left open stays
 * open. Leaving the office isn't required (people check out on the way home), but the location
 * must be genuine.
 */
class CheckOutUseCase(
    private val sessionStore: SessionStore,
    private val attendanceRepository: AttendanceRepository,
    private val readDeviceLocation: ReadDeviceLocationUseCase,
    private val clock: AppClock,
    private val timeZone: TimeZone = TimeZone.currentSystemDefault(),
) {
    suspend operator fun invoke(): AppResult<AttendanceRecord, AttendanceError> {
        val user = sessionStore.currentUser.value
            ?: return AppResult.Failure(AttendanceError.NotSignedIn)

        val now = clock.nowMillis()
        val today = epochMillisToLocalDateTime(now, timeZone).date
        val record = attendanceRepository.records(user.id).first().recordOn(today, timeZone)
            ?: return AppResult.Failure(AttendanceError.NotCheckedInToday)
        if (record.isCheckedOut) return AppResult.Failure(AttendanceError.AlreadyCheckedOutToday)

        val fix = when (val result = readDeviceLocation()) {
            is AppResult.Success -> result.value
            is AppResult.Failure -> return result
        }

        val updated = attendanceRepository.checkOut(
            CheckOutRequest(
                userId = user.id,
                recordId = record.id,
                checkOut = AttendanceEvent(
                    atMillis = now,
                    location = fix.point,
                    accuracyMeters = fix.accuracyMeters,
                    distanceMeters = GeoDistance.metersBetween(fix.point, record.office.location),
                ),
            )
        )
        return AppResult.Success(updated)
    }
}
