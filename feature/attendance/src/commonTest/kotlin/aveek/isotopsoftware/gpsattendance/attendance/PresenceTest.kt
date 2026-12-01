package aveek.isotopsoftware.gpsattendance.attendance

import aveek.isotopsoftware.gpsattendance.attendance.data.InMemoryAttendanceRepository
import aveek.isotopsoftware.gpsattendance.attendance.domain.PresenceSegment
import aveek.isotopsoftware.gpsattendance.attendance.domain.model.AttendanceError
import aveek.isotopsoftware.gpsattendance.attendance.domain.model.AttendanceEvent
import aveek.isotopsoftware.gpsattendance.attendance.domain.model.AttendanceRecord
import aveek.isotopsoftware.gpsattendance.attendance.domain.model.AutoCheckOut
import aveek.isotopsoftware.gpsattendance.attendance.domain.model.AutoCheckOutReason
import aveek.isotopsoftware.gpsattendance.attendance.domain.model.CheckInRequest
import aveek.isotopsoftware.gpsattendance.attendance.domain.model.CheckOutRequest
import aveek.isotopsoftware.gpsattendance.attendance.domain.model.Office
import aveek.isotopsoftware.gpsattendance.attendance.domain.model.PresenceChange
import aveek.isotopsoftware.gpsattendance.attendance.domain.model.PresenceEvent
import aveek.isotopsoftware.gpsattendance.attendance.domain.presenceSegments
import aveek.isotopsoftware.gpsattendance.attendance.domain.repository.AttendanceRepository
import aveek.isotopsoftware.gpsattendance.attendance.domain.totals
import aveek.isotopsoftware.gpsattendance.attendance.domain.usecase.CloseFinishedDaysUseCase
import aveek.isotopsoftware.gpsattendance.attendance.domain.usecase.PresenceTracking
import aveek.isotopsoftware.gpsattendance.attendance.domain.usecase.RecordPresenceChangeUseCase
import aveek.isotopsoftware.gpsattendance.attendance.domain.usecase.SyncPresenceTrackingUseCase
import aveek.isotopsoftware.gpsattendance.core.location.GeoPoint
import aveek.isotopsoftware.gpsattendance.core.location.GeoRegion
import aveek.isotopsoftware.gpsattendance.core.location.GeofenceMonitor
import aveek.isotopsoftware.gpsattendance.core.location.GeofenceProblem
import aveek.isotopsoftware.gpsattendance.core.location.RegionTransition
import aveek.isotopsoftware.gpsattendance.core.result.AppResult
import aveek.isotopsoftware.gpsattendance.core.session.InMemorySessionStore
import aveek.isotopsoftware.gpsattendance.core.session.SignedInUser
import aveek.isotopsoftware.gpsattendance.core.time.AppClock
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Time away from the office: recording it, the end-of-day rule, and watching the office. */
class PresenceTest {

    private val utc = TimeZone.UTC
    private val hour = 60 * 60 * 1000L
    private val minute = 60 * 1000L
    private val nineAm = 1_764_406_800_000L // 2025-11-29 09:00 UTC
    private val office = Office("hq", "Head Office", GeoPoint(3.0, 101.0), radiusMeters = 100.0)
    private val user = SignedInUser("7", "emp", "Employee Seven", "emp@example.com", null)

    private val session = InMemorySessionStore()
    private val backend = InMemoryAttendanceRepository()
    private var now = nineAm + 3 * hour

    private val recordChange = RecordPresenceChangeUseCase(session, backend, utc)
    private val closeFinishedDays = CloseFinishedDaysUseCase(session, backend, AppClock { now }, utc)

    private suspend fun checkedInAt(millis: Long): AttendanceRecord {
        session.signIn(user)
        return backend.checkIn(CheckInRequest(user.id, office, AttendanceEvent(millis, office.location, 5.0, 0.0)))
    }

    private suspend fun stored(): AttendanceRecord = backend.records(user.id).first().single()

    // Segments

    @Test
    fun noTimeAwayIsOneStretchInTheOffice() {
        val record = record(presence = emptyList())
        assertEquals(listOf(PresenceSegment(nineAm, nineAm + 3 * hour, true)), record.presenceSegments(nineAm + 3 * hour))
    }

    @Test
    fun lunchBreakSplitsTheDay() {
        val record = record(
            presence = listOf(
                PresenceEvent(nineAm + 3 * hour, PresenceChange.LEFT_OFFICE),
                PresenceEvent(nineAm + 4 * hour, PresenceChange.RETURNED),
            ),
            checkOutAt = nineAm + 9 * hour,
        )

        val segments = record.presenceSegments(nowMillis = nineAm + 12 * hour)

        assertEquals(
            listOf(
                PresenceSegment(nineAm, nineAm + 3 * hour, true),
                PresenceSegment(nineAm + 3 * hour, nineAm + 4 * hour, false),
                PresenceSegment(nineAm + 4 * hour, nineAm + 9 * hour, true),
            ),
            segments,
        )
        assertEquals(8 * hour, segments.totals().inOfficeMillis)
        assertEquals(hour, segments.totals().awayMillis)
    }

    @Test
    fun repeatedChangesInTheSameDirectionAreIgnored() {
        val record = record(
            presence = listOf(
                PresenceEvent(nineAm + hour, PresenceChange.LEFT_OFFICE),
                PresenceEvent(nineAm + hour + 5 * minute, PresenceChange.LEFT_OFFICE),
                PresenceEvent(nineAm + 2 * hour, PresenceChange.RETURNED),
            ),
        )
        assertEquals(3, record.presenceSegments(nineAm + 3 * hour).size)
    }

    // Recording leaving and returning

    @Test
    fun leavingAndReturningAreRecorded() = runTest {
        checkedInAt(nineAm)

        recordChange("hq", RegionTransition.EXITED, nineAm + 3 * hour)
        recordChange("hq", RegionTransition.ENTERED, nineAm + 4 * hour)

        assertEquals(
            listOf(PresenceChange.LEFT_OFFICE, PresenceChange.RETURNED),
            stored().presence.map { it.change },
        )
    }

    @Test
    fun aBackendFailureIsReportedNotThrown() = runTest {
        checkedInAt(nineAm)
        val failingBackend = object : AttendanceRepository by backend {
            override fun records(userId: String) = flow<List<AttendanceRecord>> { error("Backend down") }
        }
        val record = RecordPresenceChangeUseCase(session, failingBackend, utc)

        val result = record("hq", RegionTransition.EXITED, nineAm + hour)

        assertEquals(AppResult.Failure(AttendanceError.BackendUnavailable), result)
    }

    @Test
    fun aSecondExitWhileAwayIsNotRecorded() = runTest {
        checkedInAt(nineAm)
        recordChange("hq", RegionTransition.EXITED, nineAm + hour)
        recordChange("hq", RegionTransition.EXITED, nineAm + 2 * hour)
        assertEquals(1, stored().presence.size)
    }

    @Test
    fun enteringWhileAlreadyInTheOfficeIsNotRecorded() = runTest {
        checkedInAt(nineAm)
        recordChange("hq", RegionTransition.ENTERED, nineAm + hour)
        assertTrue(stored().presence.isEmpty())
    }

    @Test
    fun nothingIsRecordedAfterCheckOut() = runTest {
        val record = checkedInAt(nineAm)
        backend.checkOut(CheckOutRequest(user.id, record.id, AttendanceEvent(nineAm + 8 * hour, office.location, 5.0, 0.0)))

        val result = recordChange("hq", RegionTransition.EXITED, nineAm + 8 * hour + minute)

        assertEquals(AppResult.Failure(AttendanceError.AlreadyCheckedOutToday), result)
        assertTrue(stored().presence.isEmpty())
    }

    @Test
    fun anotherOfficesFenceOrAnotherDayIsIgnored() = runTest {
        checkedInAt(nineAm)
        assertEquals(AppResult.Failure(AttendanceError.NotCheckedInToday), recordChange("klcc", RegionTransition.EXITED, nineAm + hour))
        assertEquals(AppResult.Failure(AttendanceError.NotCheckedInToday), recordChange("hq", RegionTransition.EXITED, nineAm + 24 * hour))
        assertTrue(stored().presence.isEmpty())
    }

    // End of day (UC2)

    @Test
    fun leftAndDidNotReturnChecksOutWhenTheyLeft() = runTest {
        checkedInAt(nineAm)
        recordChange("hq", RegionTransition.EXITED, nineAm + 8 * hour) // 17:00
        now = nineAm + 24 * hour

        closeFinishedDays()

        assertEquals(AutoCheckOut(nineAm + 8 * hour, AutoCheckOutReason.LEFT_AND_DID_NOT_RETURN), stored().autoCheckOut)
        assertEquals(nineAm + 8 * hour, stored().checkedOutAtMillis)
    }

    @Test
    fun stillInTheOfficeAtMidnightChecksOutAtTheEndOfTheDay() = runTest {
        checkedInAt(nineAm)
        recordChange("hq", RegionTransition.EXITED, nineAm + 3 * hour)
        recordChange("hq", RegionTransition.ENTERED, nineAm + 4 * hour)
        now = nineAm + 24 * hour

        closeFinishedDays()

        val endOfDay = nineAm + 15 * hour - 1 // 2025-11-29 23:59:59.999 UTC
        assertEquals(AutoCheckOut(endOfDay, AutoCheckOutReason.END_OF_DAY), stored().autoCheckOut)
    }

    @Test
    fun todayAndCheckedOutDaysAreLeftAlone() = runTest {
        val record = checkedInAt(nineAm)
        assertEquals(AppResult.Success(emptyList()), closeFinishedDays()) // still today

        backend.checkOut(CheckOutRequest(user.id, record.id, AttendanceEvent(nineAm + 8 * hour, office.location, 5.0, 0.0)))
        now = nineAm + 24 * hour
        assertEquals(AppResult.Success(emptyList()), closeFinishedDays())
        assertNull(stored().autoCheckOut)
    }

    // Watching the office

    private class FakeGeofence(var permission: Boolean) : GeofenceMonitor {
        var watching: GeoRegion? = null
        override fun hasBackgroundPermission() = permission
        override suspend fun start(region: GeoRegion): GeofenceProblem? {
            if (!permission) return GeofenceProblem.BACKGROUND_PERMISSION_MISSING
            watching = region
            return null
        }
        override suspend fun stop() {
            watching = null
        }
    }

    @Test
    fun theOfficeIsWatchedFromCheckInUntilCheckOut() = runTest {
        val fence = FakeGeofence(permission = true)
        val sync = SyncPresenceTrackingUseCase(session, backend, fence, AppClock { now }, utc)

        session.signIn(user)
        assertEquals(PresenceTracking.OFF, sync())
        assertNull(fence.watching)

        val record = checkedInAt(nineAm)
        assertEquals(PresenceTracking.ON, sync())
        assertEquals(GeoRegion("hq", office.location, 100.0), fence.watching)

        backend.checkOut(CheckOutRequest(user.id, record.id, AttendanceEvent(nineAm + 8 * hour, office.location, 5.0, 0.0)))
        assertEquals(PresenceTracking.OFF, sync())
        assertNull(fence.watching)
    }

    @Test
    fun withoutBackgroundPermissionTrackingAsksForIt() = runTest {
        val fence = FakeGeofence(permission = false)
        checkedInAt(nineAm)

        val tracking = SyncPresenceTrackingUseCase(session, backend, fence, AppClock { now }, utc)()

        assertEquals(PresenceTracking.NEEDS_BACKGROUND_PERMISSION, tracking)
    }

    @Test
    fun yesterdaysOpenDayIsNotWatched() = runTest {
        val fence = FakeGeofence(permission = true)
        checkedInAt(nineAm)
        now = nineAm + 24 * hour
        assertEquals(PresenceTracking.OFF, SyncPresenceTrackingUseCase(session, backend, fence, AppClock { now }, utc)())
        assertNull(fence.watching)
    }

    private fun record(presence: List<PresenceEvent>, checkOutAt: Long? = null) = AttendanceRecord(
        id = "r",
        userId = user.id,
        office = office,
        checkIn = AttendanceEvent(nineAm, office.location, 5.0, 0.0),
        checkOut = checkOutAt?.let { AttendanceEvent(it, office.location, 5.0, 0.0) },
        presence = presence,
    )
}
