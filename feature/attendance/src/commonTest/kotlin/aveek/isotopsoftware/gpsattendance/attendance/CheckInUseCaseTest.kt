package aveek.isotopsoftware.gpsattendance.attendance

import aveek.isotopsoftware.gpsattendance.attendance.data.InMemoryAttendanceRepository
import aveek.isotopsoftware.gpsattendance.attendance.domain.model.CheckInError
import aveek.isotopsoftware.gpsattendance.core.location.GeoPoint
import aveek.isotopsoftware.gpsattendance.core.location.LocationError
import aveek.isotopsoftware.gpsattendance.core.location.LocationFix
import aveek.isotopsoftware.gpsattendance.attendance.domain.model.Office
import aveek.isotopsoftware.gpsattendance.core.location.LocationProvider
import aveek.isotopsoftware.gpsattendance.attendance.domain.repository.OfficeRepository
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

    private val checkProximity = CheckOfficeProximityUseCase(
        sessionStore = session,
        officeRepository = object : OfficeRepository {
            override suspend fun assignedOffice(userId: String) = office
        },
        locationProvider = object : LocationProvider {
            override suspend fun currentLocation() = location
        },
    )

    private val checkIn = CheckInUseCase(
        sessionStore = session,
        attendanceRepository = records,
        checkOfficeProximity = checkProximity,
        clock = AppClock { now },
        timeZone = TimeZone.UTC,
    )

    @Test
    fun recordsAttendanceInsideTheRadius() = runTest {
        session.signIn(user)
        location = fixAt(GeoPoint(3.0005, 101.0)) // about 56 m away

        val result = checkIn(now)

        assertIs<AppResult.Success<*>>(result)
        assertEquals(1, records.records(user.id).first().size)
    }

    @Test
    fun rejectsCheckInFromOutsideTheRadius() = runTest {
        session.signIn(user)
        location = fixAt(GeoPoint(3.002, 101.0)) // about 222 m away

        val result = checkIn(now)

        val failure = assertIs<AppResult.Failure<*>>(result)
        assertIs<CheckInError.OutsideOffice>(failure.error)
        assertEquals(0, records.records(user.id).first().size)
    }

    @Test
    fun onlyASignedInEmployeeCanCheckIn() = runTest {
        val failure = assertIs<AppResult.Failure<*>>(checkIn(now))
        assertEquals(CheckInError.NotSignedIn, failure.error)
    }

    @Test
    fun allowsOneCheckInPerDay() = runTest {
        session.signIn(user)
        checkIn(now)
        now = noon + 60 * 60 * 1000 // an hour later, same day

        val failure = assertIs<AppResult.Failure<*>>(checkIn(now))
        assertEquals(CheckInError.AlreadyCheckedInToday, failure.error)
    }

    @Test
    fun allowsCheckInAgainTheNextDay() = runTest {
        session.signIn(user)
        checkIn(now)
        now = noon + 24 * 60 * 60 * 1000

        assertIs<AppResult.Success<*>>(checkIn(now))
        assertEquals(2, records.records(user.id).first().size)
    }

    @Test
    fun mockLocationIsRejected() = runTest {
        session.signIn(user)
        location = fixAt(office.location, simulated = true)

        val failure = assertIs<AppResult.Failure<*>>(checkIn(now))
        assertEquals(CheckInError.MockLocationDetected, failure.error)
        assertEquals(0, records.records(user.id).first().size)
    }

    @Test
    fun fixLessAccurateThanTheRadiusIsRejected() = runTest {
        session.signIn(user)
        location = fixAt(office.location, accuracy = 350.0)

        val failure = assertIs<AppResult.Failure<*>>(checkIn(now))
        assertIs<CheckInError.LocationTooImprecise>(failure.error)
    }

    @Test
    fun kilometreLevelAccuracyAsksForPreciseLocation() = runTest {
        session.signIn(user)
        location = fixAt(office.location, accuracy = 2_500.0) // iOS "Precise: Off"

        val failure = assertIs<AppResult.Failure<*>>(checkIn(now))
        assertEquals(CheckInError.PreciseLocationRequired, failure.error)
    }

    @Test
    fun accuracyEqualToTheRadiusIsAccepted() = runTest {
        session.signIn(user)
        location = fixAt(office.location, accuracy = 100.0)

        assertIs<AppResult.Success<*>>(checkIn(now))
    }

    @Test
    fun unknownAccuracyIsAccepted() = runTest {
        session.signIn(user)
        location = fixAt(office.location, accuracy = null)

        assertIs<AppResult.Success<*>>(checkIn(now))
    }

    @Test
    fun noFixIsReportedAsUnavailable() = runTest {
        session.signIn(user)
        location = AppResult.Failure(LocationError.Unavailable)

        val failure = assertIs<AppResult.Failure<*>>(checkIn(now))
        assertEquals(CheckInError.LocationUnavailable, failure.error)
    }

    @Test
    fun approximateOnlyPermissionAsksForPreciseLocation() = runTest {
        session.signIn(user)
        location = AppResult.Failure(LocationError.ApproximateOnly)

        val failure = assertIs<AppResult.Failure<*>>(checkIn(now))
        assertEquals(CheckInError.PreciseLocationRequired, failure.error)
    }

    @Test
    fun locationServicesOffIsReported() = runTest {
        session.signIn(user)
        location = AppResult.Failure(LocationError.ServicesDisabled)

        val failure = assertIs<AppResult.Failure<*>>(checkIn(now))
        assertEquals(CheckInError.LocationServicesOff, failure.error)
    }

    @Test
    fun secondCheckInTheSameDayNeverAsksForLocation() = runTest {
        session.signIn(user)
        checkIn(now)
        location = AppResult.Failure(LocationError.ServicesDisabled) // would fail if it were asked

        val failure = assertIs<AppResult.Failure<*>>(checkIn(now))
        assertEquals(CheckInError.AlreadyCheckedInToday, failure.error)
    }

    @Test
    fun locationPermissionDeniedIsReported() = runTest {
        session.signIn(user)
        location = AppResult.Failure(LocationError.PermissionDenied)

        val failure = assertIs<AppResult.Failure<*>>(checkIn(now))
        assertEquals(CheckInError.LocationPermissionDenied, failure.error)
    }

    @Test
    fun proximityReportsTheDistanceWithoutRecording() = runTest {
        session.signIn(user)
        location = fixAt(GeoPoint(3.002, 101.0)) // about 222 m away

        val proximity = assertIs<AppResult.Success<*>>(checkProximity()).value as OfficeProximity
        assertEquals(false, proximity.isWithinRadius)
        assertEquals(0, records.records(user.id).first().size)
    }

    @Test
    fun checkInNeedsAnIdentityConfirmation() = runTest {
        session.signIn(user)

        val failure = assertIs<AppResult.Failure<*>>(checkIn(null))
        assertEquals(CheckInError.IdentityNotConfirmed, failure.error)
        assertEquals(0, records.records(user.id).first().size)
    }

    @Test
    fun staleIdentityConfirmationIsRejected() = runTest {
        session.signIn(user)
        val confirmedAt = now - IDENTITY_CONFIRMATION_VALID_MILLIS - 1

        val failure = assertIs<AppResult.Failure<*>>(checkIn(confirmedAt))
        assertEquals(CheckInError.IdentityNotConfirmed, failure.error)
    }

    @Test
    fun confirmationWithinTwoMinutesIsAccepted() = runTest {
        session.signIn(user)

        assertIs<AppResult.Success<*>>(checkIn(now - IDENTITY_CONFIRMATION_VALID_MILLIS))
    }
}
