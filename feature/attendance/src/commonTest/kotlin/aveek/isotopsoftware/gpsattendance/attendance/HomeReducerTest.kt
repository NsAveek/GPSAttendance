package aveek.isotopsoftware.gpsattendance.attendance

import aveek.isotopsoftware.gpsattendance.attendance.domain.model.AttendanceEvent
import aveek.isotopsoftware.gpsattendance.attendance.domain.model.AttendanceRecord
import aveek.isotopsoftware.gpsattendance.attendance.domain.model.Office
import aveek.isotopsoftware.gpsattendance.attendance.presentation.HomeAction
import aveek.isotopsoftware.gpsattendance.attendance.presentation.checkOutEffect
import aveek.isotopsoftware.gpsattendance.core.location.GeoPoint
import aveek.isotopsoftware.gpsattendance.attendance.domain.model.AttendanceError
import aveek.isotopsoftware.gpsattendance.attendance.presentation.HomeEffect
import aveek.isotopsoftware.gpsattendance.attendance.presentation.HomeState
import aveek.isotopsoftware.gpsattendance.attendance.presentation.PresenceStatus
import aveek.isotopsoftware.gpsattendance.attendance.presentation.checkInEffect
import aveek.isotopsoftware.gpsattendance.attendance.presentation.checkInMessage
import aveek.isotopsoftware.gpsattendance.attendance.presentation.reduceHome
import aveek.isotopsoftware.gpsattendance.core.result.AppResult
import aveek.isotopsoftware.gpsattendance.core.session.SignedInUser
import aveek.isotopsoftware.gpsattendance.core.time.millisUntilNextLocalMidnight
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class HomeReducerTest {

    private val utc = TimeZone.UTC
    private val user = SignedInUser("7", "emp", "Employee Seven", "emp@example.com", null)
    private val noonNov29 = 1_764_417_600_000L // 2025-11-29 12:00 UTC
    private val dayMillis = 24 * 60 * 60 * 1000L

    private val office = Office("hq", "Head Office", GeoPoint(3.0, 101.0), radiusMeters = 100.0)

    private fun event(atMillis: Long) = AttendanceEvent(atMillis, office.location, 5.0, 20.0)
    private fun record(atMillis: Long, checkOutAt: Long? = null) =
        AttendanceRecord("r$atMillis", user.id, office, event(atMillis), checkOutAt?.let { event(it) })

    @Test
    fun checkedInTodayShowsTheTimeAndDisablesTheButton() {
        val state = reduceHome(HomeState(), user, listOf(record(noonNov29)), LocalDate.parse("2025-11-29"), office, utc)

        assertTrue(state.checkedInToday)
        assertFalse(state.canCheckIn)
        assertEquals("Checked in at 12:00 · Head Office", state.todayStatus)
    }

    @Test
    fun yesterdaysCheckInDoesNotCountAfterMidnight() {
        val yesterday = reduceHome(HomeState(), user, listOf(record(noonNov29)), LocalDate.parse("2025-11-29"), office, utc)

        val nextDay = reduceHome(yesterday, user, listOf(record(noonNov29)), LocalDate.parse("2025-11-30"), office, utc)

        assertFalse(nextDay.checkedInToday)
        // Attend works again once the employee is at the office and verified
        assertTrue(nextDay.copy(presence = PresenceStatus.AT_OFFICE, identityVerified = true).canCheckIn)
        assertEquals("You haven't checked in today", nextDay.todayStatus)
    }

    @Test
    fun showsAtMostFiveRecentCheckIns() {
        val records = (0 until 8).map { record(noonNov29 - it * dayMillis) }

        val state = reduceHome(HomeState(), user, records, LocalDate.parse("2025-11-29"), office, utc)

        assertEquals(5, state.recentRecords.size)
        assertEquals("Sat, 29 Nov 2025", state.recentRecords.first().dateLabel)
    }

    @Test
    fun outsideOfficeMessageGivesTheDistance() {
        val message = checkInMessage(AppResult.Failure(AttendanceError.OutsideOffice(220.4, 100.0)), utc)
        assertEquals("You're 220 m from the office. Move within 100 m to check in.", message)
    }

    @Test
    fun locationServicesOffAsksToOpenLocationSettings() {
        val effect = checkInEffect(AppResult.Failure(AttendanceError.LocationServicesOff), utc)
        assertEquals(HomeEffect.PromptEnableLocationServices, effect)
    }

    @Test
    fun otherFailuresShowAMessage() {
        val effect = checkInEffect(AppResult.Failure(AttendanceError.AlreadyCheckedInToday), utc)
        assertEquals(HomeEffect.ShowMessage("You've already checked in today."), effect)
    }

    @Test
    fun nextMidnightIsTwelveHoursAfterNoon() {
        assertEquals(12 * 60 * 60 * 1000L, millisUntilNextLocalMidnight(noonNov29, utc))
    }

    @Test
    fun afterCheckingInCheckoutIsTheAction() {
        val state = reduceHome(HomeState(), user, listOf(record(noonNov29)), LocalDate.parse("2025-11-29"), office, utc)

        assertEquals(HomeAction.CHECK_OUT, state.primaryAction)
        assertEquals("Check out", state.primaryActionLabel)
        assertTrue(state.primaryActionEnabled)
    }

    @Test
    fun afterCheckingOutTheCardIsDoneForTheDay() {
        val evening = noonNov29 + 6 * 60 * 60 * 1000L
        val state = reduceHome(
            HomeState(), user, listOf(record(noonNov29, checkOutAt = evening)), LocalDate.parse("2025-11-29"), office, utc,
        )

        assertTrue(state.checkedOutToday)
        assertEquals(HomeAction.NO_ACTION, state.primaryAction)
        assertEquals("Done for today", state.primaryActionLabel)
        assertFalse(state.primaryActionEnabled)
        assertEquals("Checked in at 12:00 · Checked out at 18:00", state.todayStatus)
        assertEquals("In 12:00 · Out 18:00", state.recentRecords.first().timeLabel)
    }

    @Test
    fun checkoutDisappearsAtMidnightAndTheFlowStartsAgain() {
        val checkedIn = reduceHome(HomeState(), user, listOf(record(noonNov29)), LocalDate.parse("2025-11-29"), office, utc)

        val nextDay = reduceHome(checkedIn, user, listOf(record(noonNov29)), LocalDate.parse("2025-11-30"), office, utc)

        assertFalse(nextDay.checkedInToday)
        assertFalse(nextDay.canCheckOut)
        assertTrue(nextDay.primaryAction != HomeAction.CHECK_OUT)
    }

    @Test
    fun withoutAnOfficeTheCardAsksToChooseOne() {
        val state = reduceHome(HomeState(), user, emptyList(), LocalDate.parse("2025-11-29"), office = null, timeZone = utc)

        assertEquals(PresenceStatus.NO_OFFICE, state.presence)
        assertEquals(HomeAction.CHOOSE_OFFICE, state.primaryAction)
        assertTrue(state.primaryActionEnabled)
        assertEquals("", state.checkInHint)
    }

    @Test
    fun choosingAnOfficeStartsTheLocationCheck() {
        val noOffice = reduceHome(HomeState(), user, emptyList(), LocalDate.parse("2025-11-29"), office = null, timeZone = utc)

        val chosen = reduceHome(noOffice, user, emptyList(), LocalDate.parse("2025-11-29"), office, utc)

        assertEquals(PresenceStatus.CHECKING, chosen.presence)
        assertEquals("Head Office", chosen.officeName)
        assertEquals("Attend unlocks within 100 m of Head Office.", chosen.checkInHint)
    }

    @Test
    fun checkoutMessages() {
        val evening = noonNov29 + 6 * 60 * 60 * 1000L
        assertEquals(
            HomeEffect.ShowMessage("Checked out at 18:00"),
            checkOutEffect(AppResult.Success(record(noonNov29, checkOutAt = evening)), utc),
        )
        assertEquals(
            HomeEffect.PromptEnableLocationServices,
            checkOutEffect(AppResult.Failure(AttendanceError.LocationServicesOff), utc),
        )
        assertEquals(
            HomeEffect.ShowMessage("Allow location access to check out."),
            checkOutEffect(AppResult.Failure(AttendanceError.LocationPermissionDenied), utc),
        )
    }
}
