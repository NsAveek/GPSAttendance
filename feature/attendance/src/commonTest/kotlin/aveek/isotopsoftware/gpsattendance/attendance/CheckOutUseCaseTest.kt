package aveek.isotopsoftware.gpsattendance.attendance

import aveek.isotopsoftware.gpsattendance.attendance.data.InMemoryAttendanceRepository
import aveek.isotopsoftware.gpsattendance.attendance.domain.model.AttendanceError
import aveek.isotopsoftware.gpsattendance.attendance.domain.model.AttendanceEvent
import aveek.isotopsoftware.gpsattendance.attendance.domain.model.AttendanceRecord
import aveek.isotopsoftware.gpsattendance.attendance.domain.model.CheckInRequest
import aveek.isotopsoftware.gpsattendance.attendance.domain.model.Office
import aveek.isotopsoftware.gpsattendance.attendance.domain.usecase.CheckOutUseCase
import aveek.isotopsoftware.gpsattendance.attendance.domain.usecase.ReadDeviceLocationUseCase
import aveek.isotopsoftware.gpsattendance.core.location.GeoPoint
import aveek.isotopsoftware.gpsattendance.core.location.LocationError
import aveek.isotopsoftware.gpsattendance.core.location.LocationFix
import aveek.isotopsoftware.gpsattendance.core.location.LocationProvider
import aveek.isotopsoftware.gpsattendance.core.result.AppResult
import aveek.isotopsoftware.gpsattendance.core.session.InMemorySessionStore
import aveek.isotopsoftware.gpsattendance.core.session.SignedInUser
import aveek.isotopsoftware.gpsattendance.core.time.AppClock
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class CheckOutUseCaseTest {

    private val office = Office("hq", "Head Office", GeoPoint(3.0, 101.0), radiusMeters = 100.0)
    private val user = SignedInUser("7", "emp", "Employee Seven", "emp@example.com", null)
    private val nineAm = 1_764_406_800_000L // 2025-11-29 09:00 UTC
    private val hour = 60 * 60 * 1000L

    private val session = InMemorySessionStore()
    private val backend = InMemoryAttendanceRepository()
    private var location: AppResult<LocationFix, LocationError> =
        AppResult.Success(LocationFix(GeoPoint(3.01, 101.0), 15.0, isSimulated = false)) // about 1.1 km away
    private var now = nineAm + 9 * hour

    private val checkOut = CheckOutUseCase(
        sessionStore = session,
        attendanceRepository = backend,
        readDeviceLocation = ReadDeviceLocationUseCase(
            object : LocationProvider {
                override suspend fun currentLocation() = location
            }
        ),
        clock = AppClock { now },
        timeZone = TimeZone.UTC,
    )

    private suspend fun checkedInAt(millis: Long) {
        session.signIn(user)
        backend.checkIn(CheckInRequest(user.id, office, AttendanceEvent(millis, office.location, 5.0, 0.0)))
    }

    @Test
    fun checksOutAndSendsTheLocation() = runTest {
        checkedInAt(nineAm)

        val record = assertIs<AppResult.Success<*>>(checkOut()).value as AttendanceRecord

        val checkOutEvent = requireNotNull(record.checkOut)
        assertEquals(now, checkOutEvent.atMillis)
        assertEquals(GeoPoint(3.01, 101.0), checkOutEvent.location)
        assertEquals(15.0, checkOutEvent.accuracyMeters)
        assertTrue(checkOutEvent.distanceMeters in 1_000.0..1_200.0)
        // The backend keeps both the check-in and the check-out
        val stored = backend.records(user.id).first().single()
        assertEquals(nineAm, stored.checkIn.atMillis)
        assertEquals(checkOutEvent, stored.checkOut)
    }

    @Test
    fun needsACheckInFromToday() = runTest {
        session.signIn(user)

        val failure = assertIs<AppResult.Failure<*>>(checkOut())
        assertEquals(AttendanceError.NotCheckedInToday, failure.error)
    }

    @Test
    fun yesterdaysOpenCheckInCanNotBeClosedAfterMidnight() = runTest {
        checkedInAt(nineAm)
        now = nineAm + 24 * hour

        val failure = assertIs<AppResult.Failure<*>>(checkOut())
        assertEquals(AttendanceError.NotCheckedInToday, failure.error)
        assertEquals(null, backend.records(user.id).first().single().checkOut)
    }

    @Test
    fun onlyOneCheckOutPerDay() = runTest {
        checkedInAt(nineAm)
        checkOut()
        now += hour

        val failure = assertIs<AppResult.Failure<*>>(checkOut())
        assertEquals(AttendanceError.AlreadyCheckedOutToday, failure.error)
    }

    @Test
    fun mockLocationIsRejected() = runTest {
        checkedInAt(nineAm)
        location = AppResult.Success(LocationFix(office.location, 5.0, isSimulated = true))

        val failure = assertIs<AppResult.Failure<*>>(checkOut())
        assertEquals(AttendanceError.MockLocationDetected, failure.error)
        assertEquals(null, backend.records(user.id).first().single().checkOut)
    }

    @Test
    fun locationServicesOffIsReported() = runTest {
        checkedInAt(nineAm)
        location = AppResult.Failure(LocationError.ServicesDisabled)

        val failure = assertIs<AppResult.Failure<*>>(checkOut())
        assertEquals(AttendanceError.LocationServicesOff, failure.error)
    }

    @Test
    fun signedOutCanNotCheckOut() = runTest {
        val failure = assertIs<AppResult.Failure<*>>(checkOut())
        assertEquals(AttendanceError.NotSignedIn, failure.error)
    }
}
