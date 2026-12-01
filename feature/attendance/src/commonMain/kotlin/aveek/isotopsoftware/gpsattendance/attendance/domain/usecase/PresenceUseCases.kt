package aveek.isotopsoftware.gpsattendance.attendance.domain.usecase

import aveek.isotopsoftware.gpsattendance.attendance.domain.model.AttendanceError
import aveek.isotopsoftware.gpsattendance.attendance.domain.model.AttendanceRecord
import aveek.isotopsoftware.gpsattendance.attendance.domain.model.AutoCheckOut
import aveek.isotopsoftware.gpsattendance.attendance.domain.model.AutoCheckOutReason
import aveek.isotopsoftware.gpsattendance.attendance.domain.model.AutoCheckOutRequest
import aveek.isotopsoftware.gpsattendance.attendance.domain.model.PresenceChange
import aveek.isotopsoftware.gpsattendance.attendance.domain.model.PresenceEvent
import aveek.isotopsoftware.gpsattendance.attendance.domain.model.PresenceRequest
import aveek.isotopsoftware.gpsattendance.attendance.domain.recordOn
import aveek.isotopsoftware.gpsattendance.attendance.domain.repository.AttendanceRepository
import aveek.isotopsoftware.gpsattendance.core.location.GeoRegion
import aveek.isotopsoftware.gpsattendance.core.location.GeofenceMonitor
import aveek.isotopsoftware.gpsattendance.core.location.GeofenceProblem
import aveek.isotopsoftware.gpsattendance.core.location.RegionTransition
import aveek.isotopsoftware.gpsattendance.core.result.AppResult
import aveek.isotopsoftware.gpsattendance.core.session.SessionStore
import aveek.isotopsoftware.gpsattendance.core.time.AppClock
import aveek.isotopsoftware.gpsattendance.core.time.endOfLocalDayMillis
import aveek.isotopsoftware.gpsattendance.core.time.epochMillisToLocalDateTime
import kotlinx.coroutines.flow.first
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.datetime.TimeZone

/**
 * Records that the employee left the office radius or came back (from the OS geofence). Only
 * counts between today's check-in and check-out, for the office they checked in at. A change in
 * the direction they're already in (for example a repeated "left") is ignored.
 *
 * @return the record after the change, or unchanged when nothing needed recording.
 */
class RecordPresenceChangeUseCase(
    private val sessionStore: SessionStore,
    private val attendanceRepository: AttendanceRepository,
    private val timeZone: TimeZone = TimeZone.currentSystemDefault(),
) {
    suspend operator fun invoke(
        officeId: String,
        transition: RegionTransition,
        atMillis: Long,
    ): AppResult<AttendanceRecord, AttendanceError> {
        val user = sessionStore.currentUser.value ?: return AppResult.Failure(AttendanceError.NotSignedIn)
        val day = epochMillisToLocalDateTime(atMillis, timeZone).date
        val records = try {
            attendanceRepository.records(user.id).first()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return AppResult.Failure(AttendanceError.BackendUnavailable)
        }
        val record = records.recordOn(day, timeZone)
            ?.takeIf { it.office.id == officeId && atMillis >= it.checkedInAtMillis }
            ?: return AppResult.Failure(AttendanceError.NotCheckedInToday)
        if (record.isCheckedOut) return AppResult.Failure(AttendanceError.AlreadyCheckedOutToday)

        val change = when (transition) {
            RegionTransition.EXITED -> PresenceChange.LEFT_OFFICE
            RegionTransition.ENTERED -> PresenceChange.RETURNED
        }
        val alreadyThere = (change == PresenceChange.LEFT_OFFICE) == record.isAway
        if (alreadyThere) return AppResult.Success(record)

        return try {
            AppResult.Success(
                attendanceRepository.recordPresence(PresenceRequest(user.id, record.id, PresenceEvent(atMillis, change)))
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AppResult.Failure(AttendanceError.BackendUnavailable)
        }
    }
}

/**
 * Closes past days that were never checked out, as the clock resets at midnight:
 * - left the office and didn't come back: checked out when they left;
 * - still at the office: checked out at 23:59 that day.
 *
 * The backend will do this itself; until then the app runs it when Home opens and at midnight.
 * @return the records that were closed, or [AttendanceError.BackendUnavailable].
 */
class CloseFinishedDaysUseCase(
    private val sessionStore: SessionStore,
    private val attendanceRepository: AttendanceRepository,
    private val clock: AppClock,
    private val timeZone: TimeZone = TimeZone.currentSystemDefault(),
) {
    suspend operator fun invoke(): AppResult<List<AttendanceRecord>, AttendanceError> {
        val user = sessionStore.currentUser.value ?: return AppResult.Failure(AttendanceError.NotSignedIn)
        val today = epochMillisToLocalDateTime(clock.nowMillis(), timeZone).date
        return try {
            AppResult.Success(
                attendanceRepository.records(user.id).first()
                    .filter { !it.isCheckedOut && epochMillisToLocalDateTime(it.checkedInAtMillis, timeZone).date < today }
                    .map { record ->
                        attendanceRepository.autoCheckOut(AutoCheckOutRequest(user.id, record.id, autoCheckOutFor(record)))
                    }
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Tried again on the next start or at the next midnight
            AppResult.Failure(AttendanceError.BackendUnavailable)
        }
    }

    private fun autoCheckOutFor(record: AttendanceRecord): AutoCheckOut {
        val lastChange = record.presence.maxByOrNull { it.atMillis }
        return if (lastChange?.change == PresenceChange.LEFT_OFFICE) {
            AutoCheckOut(lastChange.atMillis, AutoCheckOutReason.LEFT_AND_DID_NOT_RETURN)
        } else {
            val day = epochMillisToLocalDateTime(record.checkedInAtMillis, timeZone).date
            AutoCheckOut(endOfLocalDayMillis(day, timeZone), AutoCheckOutReason.END_OF_DAY)
        }
    }
}

/** Whether leaving and returning are being counted for today. */
enum class PresenceTracking {
    /** Not checked in, or already checked out: nothing to watch. */
    OFF,
    ON,

    /** Checked in, but time away can't be counted without "Allow all the time" / "Always". */
    NEEDS_BACKGROUND_PERMISSION,

    /** Checked in, but the system couldn't watch the office (for example Location is off). */
    UNAVAILABLE,
}

/**
 * Watches the office with the OS geofence from check-in until check-out or midnight, and stops
 * otherwise. Safe to call often: it starts or stops to match today's record. Never throws: a
 * failure (backend or system) is reported as [PresenceTracking.UNAVAILABLE].
 */
class SyncPresenceTrackingUseCase(
    private val sessionStore: SessionStore,
    private val attendanceRepository: AttendanceRepository,
    private val geofenceMonitor: GeofenceMonitor,
    private val clock: AppClock,
    private val timeZone: TimeZone = TimeZone.currentSystemDefault(),
) {
    suspend operator fun invoke(): PresenceTracking = try {
        sync()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        PresenceTracking.UNAVAILABLE
    }

    private suspend fun sync(): PresenceTracking {
        val user = sessionStore.currentUser.value
        val today = epochMillisToLocalDateTime(clock.nowMillis(), timeZone).date
        val openRecord = user?.let { attendanceRepository.records(it.id).first().recordOn(today, timeZone) }
            ?.takeUnless { it.isCheckedOut }
        if (openRecord == null) {
            geofenceMonitor.stop()
            return PresenceTracking.OFF
        }
        val office = openRecord.office
        return when (geofenceMonitor.start(GeoRegion(office.id, office.location, office.radiusMeters))) {
            null -> PresenceTracking.ON
            GeofenceProblem.BACKGROUND_PERMISSION_MISSING -> PresenceTracking.NEEDS_BACKGROUND_PERMISSION
            GeofenceProblem.UNAVAILABLE -> PresenceTracking.UNAVAILABLE
        }
    }
}
