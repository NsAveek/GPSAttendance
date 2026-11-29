package aveek.isotopsoftware.gpsattendance.attendance

import aveek.isotopsoftware.gpsattendance.attendance.data.InMemoryAttendanceRepository
import aveek.isotopsoftware.gpsattendance.attendance.domain.model.AttendanceError
import aveek.isotopsoftware.gpsattendance.attendance.domain.model.AttendanceRecord
import aveek.isotopsoftware.gpsattendance.core.location.GeoPoint
import aveek.isotopsoftware.gpsattendance.core.location.LocationError
import aveek.isotopsoftware.gpsattendance.core.location.LocationFix
import aveek.isotopsoftware.gpsattendance.attendance.domain.model.Office
import aveek.isotopsoftware.gpsattendance.core.location.LocationProvider
import aveek.isotopsoftware.gpsattendance.attendance.data.KeyValueOfficeRepository
import aveek.isotopsoftware.gpsattendance.attendance.domain.usecase.ReadDeviceLocationUseCase
import aveek.isotopsoftware.gpsattendance.core.storage.InMemoryKeyValueStore
import aveek.isotopsoftware.gpsattendance.attendance.domain.usecase.CheckInUseCase
import aveek.isotopsoftware.gpsattendance.attendance.domain.usecase.CheckOfficeProximityUseCase
import aveek.isotopsoftware.gpsattendance.attendance.domain.usecase.IDENTITY_CONFIRMATION_VALID_MILLIS
import aveek.isotopsoftware.gpsattendance.attendance.domain.usecase.OfficeProximity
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

class CheckInUseCaseTest {

    private val office = Office("hq", "Head Office", GeoPoint(3.0, 101.0), radiusMeters = 100.0)
    private val user = SignedInUser("7", "emp", "Employee Seven", "emp@example.com", null)
    private val noon = 1_764_417_600_000L // 2025-11-29 12:00 UTC

    private val session = InMemorySessionStore()
    private val records = InMemoryAttendanceRepository()
    private var location: AppResult<LocationFix, LocationError> = fixAt(office.location)
    private var now = noon

    private fun fixAt(point: GeoPoint, accuracy: Double? = 10.0, simulated: Boolean = false) =
        AppResult.Success(LocationFix(point, accuracy, simulated))

    private val offices = KeyValueOfficeRepository(InMemoryKeyValueStore(), listOf(office))

    private val checkProximity = CheckOfficeProximityUseCase(
        sessionStore = session,
        officeRepository = offices,
        readDeviceLocation = ReadDeviceLocationUseCase(
            object : LocationProvider {
                override suspend fun currentLocation() = location
            }
        ),
    )

    private suspend fun signInWithOffice() {
        session.signIn(user)
        offices.selectOffice(user.id, office)
    }

    private val checkIn = CheckInUseCase(
        sessionStore = session,
        attendanceRepository = records,
        checkOfficeProximity = checkProximity,
        clock = AppClock { now },
        timeZone = TimeZone.UTC,
    )

    @Test
    fun recordsAttendanceInsideTheRadius() = runTest {
        signInWithOffice()
        location = fixAt(GeoPoint(3.0005, 101.0)) // about 56 m away

        val result = checkIn(now)

        assertIs<AppResult.Success<*>>(result)
        assertEquals(1, records.records(user.id).first().size)
    }

    @Test
    fun rejectsCheckInFromOutsideTheRadius() = runTest {
        signInWithOffice()
        location = fixAt(GeoPoint(3.002, 101.0)) // about 222 m away

        val result = checkIn(now)

        val failure = assertIs<AppResult.Failure<*>>(result)
        assertIs<AttendanceError.OutsideOffice>(failure.error)
        assertEquals(0, records.records(user.id).first().size)
    }

    @Test
    fun onlyASignedInEmployeeCanCheckIn() = runTest {
        val failure = assertIs<AppResult.Failure<*>>(checkIn(now))
        assertEquals(AttendanceError.NotSignedIn, failure.error)
    }

    @Test
    fun allowsOneCheckInPerDay() = runTest {
        signInWithOffice()
        checkIn(now)
        now = noon + 60 * 60 * 1000 // an hour later, same day

        val failure = assertIs<AppResult.Failure<*>>(checkIn(now))
        assertEquals(AttendanceError.AlreadyCheckedInToday, failure.error)
    }

    @Test
    fun allowsCheckInAgainTheNextDay() = runTest {
        signInWithOffice()
        checkIn(now)
        now = noon + 24 * 60 * 60 * 1000

        assertIs<AppResult.Success<*>>(checkIn(now))
        assertEquals(2, records.records(user.id).first().size)
    }

    @Test
    fun mockLocationIsRejected() = runTest {
        signInWithOffice()
        location = fixAt(office.location, simulated = true)

        val failure = assertIs<AppResult.Failure<*>>(checkIn(now))
        assertEquals(AttendanceError.MockLocationDetected, failure.error)
        assertEquals(0, records.records(user.id).first().size)
    }

    @Test
    fun fixLessAccurateThanTheRadiusIsRejected() = runTest {
        signInWithOffice()
        location = fixAt(office.location, accuracy = 350.0)

        val failure = assertIs<AppResult.Failure<*>>(checkIn(now))
        assertIs<AttendanceError.LocationTooImprecise>(failure.error)
    }

    @Test
    fun kilometreLevelAccuracyAsksForPreciseLocation() = runTest {
        signInWithOffice()
        location = fixAt(office.location, accuracy = 2_500.0) // iOS "Precise: Off"

        val failure = assertIs<AppResult.Failure<*>>(checkIn(now))
        assertEquals(AttendanceError.PreciseLocationRequired, failure.error)
    }

    @Test
    fun accuracyEqualToTheRadiusIsAccepted() = runTest {
        signInWithOffice()
        location = fixAt(office.location, accuracy = 100.0)

        assertIs<AppResult.Success<*>>(checkIn(now))
    }

    @Test
    fun unknownAccuracyIsAccepted() = runTest {
        signInWithOffice()
        location = fixAt(office.location, accuracy = null)

        assertIs<AppResult.Success<*>>(checkIn(now))
    }

    @Test
    fun noFixIsReportedAsUnavailable() = runTest {
        signInWithOffice()
        location = AppResult.Failure(LocationError.Unavailable)

        val failure = assertIs<AppResult.Failure<*>>(checkIn(now))
        assertEquals(AttendanceError.LocationUnavailable, failure.error)
    }

    @Test
    fun approximateOnlyPermissionAsksForPreciseLocation() = runTest {
        signInWithOffice()
        location = AppResult.Failure(LocationError.ApproximateOnly)

        val failure = assertIs<AppResult.Failure<*>>(checkIn(now))
        assertEquals(AttendanceError.PreciseLocationRequired, failure.error)
    }

    @Test
    fun locationServicesOffIsReported() = runTest {
        signInWithOffice()
        location = AppResult.Failure(LocationError.ServicesDisabled)

        val failure = assertIs<AppResult.Failure<*>>(checkIn(now))
        assertEquals(AttendanceError.LocationServicesOff, failure.error)
    }

    @Test
    fun secondCheckInTheSameDayNeverAsksForLocation() = runTest {
        signInWithOffice()
        checkIn(now)
        location = AppResult.Failure(LocationError.ServicesDisabled) // would fail if it were asked

        val failure = assertIs<AppResult.Failure<*>>(checkIn(now))
        assertEquals(AttendanceError.AlreadyCheckedInToday, failure.error)
    }

    @Test
    fun locationPermissionDeniedIsReported() = runTest {
        signInWithOffice()
        location = AppResult.Failure(LocationError.PermissionDenied)

        val failure = assertIs<AppResult.Failure<*>>(checkIn(now))
        assertEquals(AttendanceError.LocationPermissionDenied, failure.error)
    }

    @Test
    fun proximityReportsTheDistanceWithoutRecording() = runTest {
        signInWithOffice()
        location = fixAt(GeoPoint(3.002, 101.0)) // about 222 m away

        val proximity = assertIs<AppResult.Success<*>>(checkProximity()).value as OfficeProximity
        assertEquals(false, proximity.isWithinRadius)
        assertEquals(0, records.records(user.id).first().size)
    }

    @Test
    fun checkInNeedsAnIdentityConfirmation() = runTest {
        signInWithOffice()

        val failure = assertIs<AppResult.Failure<*>>(checkIn(null))
        assertEquals(AttendanceError.IdentityNotConfirmed, failure.error)
        assertEquals(0, records.records(user.id).first().size)
    }

    @Test
    fun staleIdentityConfirmationIsRejected() = runTest {
        signInWithOffice()
        val confirmedAt = now - IDENTITY_CONFIRMATION_VALID_MILLIS - 1

        val failure = assertIs<AppResult.Failure<*>>(checkIn(confirmedAt))
        assertEquals(AttendanceError.IdentityNotConfirmed, failure.error)
    }

    @Test
    fun confirmationWithinTwoMinutesIsAccepted() = runTest {
        signInWithOffice()

        assertIs<AppResult.Success<*>>(checkIn(now - IDENTITY_CONFIRMATION_VALID_MILLIS))
    }

    @Test
    fun checkInNeedsAChosenOffice() = runTest {
        session.signIn(user) // no office chosen
        location = AppResult.Failure(LocationError.ServicesDisabled) // would fail if it were asked

        val failure = assertIs<AppResult.Failure<*>>(checkIn(now))
        assertEquals(AttendanceError.NoOfficeSelected, failure.error)
    }

    @Test
    fun checkInSendsTheOfficeAndTheDeviceLocation() = runTest {
        signInWithOffice()
        val here = GeoPoint(3.0005, 101.0)
        location = fixAt(here, accuracy = 8.0)

        val record = assertIs<AppResult.Success<*>>(checkIn(now)).value as AttendanceRecord

        assertEquals(office, record.office)
        assertEquals(here, record.checkIn.location)
        assertEquals(8.0, record.checkIn.accuracyMeters)
        assertEquals(now, record.checkIn.atMillis)
        assertEquals(null, record.checkOut)
    }
}
