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

/** A fingerprint / Face ID / screen-lock confirmation is accepted for this long. */
const val IDENTITY_CONFIRMATION_VALID_MILLIS = 2 * 60_000L

/**
 * Records attendance for the signed-in employee. It only counts when they have confirmed their
 * identity in the last two minutes, are within the office radius, from a genuine (not mocked)
 * device location, and once per local day. The location is always checked again here, at the
 * moment of the check-in.
 */
class CheckInUseCase(
    private val sessionStore: SessionStore,
    private val attendanceRepository: AttendanceRepository,
    private val checkOfficeProximity: CheckOfficeProximityUseCase,
    private val clock: AppClock,
    private val timeZone: TimeZone = TimeZone.currentSystemDefault(),
) {
    /** @param identityConfirmedAtMillis when the platform's identity check last succeeded. */
    suspend operator fun invoke(identityConfirmedAtMillis: Long?): AppResult<AttendanceRecord, CheckInError> {
        val user = sessionStore.currentUser.value
            ?: return AppResult.Failure(CheckInError.NotSignedIn)

        val now = clock.nowMillis()
        if (!isIdentityConfirmationValid(identityConfirmedAtMillis, now)) {
            return AppResult.Failure(CheckInError.IdentityNotConfirmed)
        }

        // Check this first, so a second tap never triggers a location request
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

/** True when the identity was confirmed within [IDENTITY_CONFIRMATION_VALID_MILLIS] of [nowMillis]. */
fun isIdentityConfirmationValid(confirmedAtMillis: Long?, nowMillis: Long): Boolean =
    confirmedAtMillis != null && nowMillis - confirmedAtMillis in 0..IDENTITY_CONFIRMATION_VALID_MILLIS
