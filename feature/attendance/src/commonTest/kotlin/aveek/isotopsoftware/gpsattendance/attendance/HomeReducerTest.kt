package aveek.isotopsoftware.gpsattendance.attendance

import aveek.isotopsoftware.gpsattendance.attendance.domain.model.AttendanceRecord
import aveek.isotopsoftware.gpsattendance.attendance.domain.model.CheckInError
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

    private fun record(atMillis: Long) = AttendanceRecord("r$atMillis", user.id, "Head Office", atMillis, 20.0)

    @Test
    fun checkedInTodayShowsTheTimeAndDisablesTheButton() {
        val state = reduceHome(HomeState(), user, listOf(record(noonNov29)), LocalDate.parse("2025-11-29"), utc)

        assertTrue(state.checkedInToday)
        assertFalse(state.canCheckIn)
        assertEquals("Checked in at 12:00 · Head Office", state.todayStatus)
    }

    @Test
    fun yesterdaysCheckInDoesNotCountAfterMidnight() {
        val yesterday = reduceHome(HomeState(), user, listOf(record(noonNov29)), LocalDate.parse("2025-11-29"), utc)

        val nextDay = reduceHome(yesterday, user, listOf(record(noonNov29)), LocalDate.parse("2025-11-30"), utc)

        assertFalse(nextDay.checkedInToday)
        // Attend works again once the employee is at the office and verified
        assertTrue(nextDay.copy(presence = PresenceStatus.AT_OFFICE, identityVerified = true).canCheckIn)
        assertEquals("You haven't checked in today", nextDay.todayStatus)
    }

    @Test
    fun showsAtMostFiveRecentCheckIns() {
        val records = (0 until 8).map { record(noonNov29 - it * dayMillis) }

        val state = reduceHome(HomeState(), user, records, LocalDate.parse("2025-11-29"), utc)

        assertEquals(5, state.recentRecords.size)
        assertEquals("Sat, 29 Nov 2025", state.recentRecords.first().dateLabel)
    }

    @Test
    fun outsideOfficeMessageGivesTheDistance() {
        val message = checkInMessage(AppResult.Failure(CheckInError.OutsideOffice(220.4, 100.0)), utc)
        assertEquals("You're 220 m from the office. Move within 100 m to check in.", message)
    }

    @Test
    fun locationServicesOffAsksToOpenLocationSettings() {
        val effect = checkInEffect(AppResult.Failure(CheckInError.LocationServicesOff), utc)
        assertEquals(HomeEffect.PromptEnableLocationServices, effect)
    }

    @Test
    fun otherFailuresShowAMessage() {
        val effect = checkInEffect(AppResult.Failure(CheckInError.AlreadyCheckedInToday), utc)
        assertEquals(HomeEffect.ShowMessage("You've already checked in today."), effect)
    }

    @Test
    fun nextMidnightIsTwelveHoursAfterNoon() {
        assertEquals(12 * 60 * 60 * 1000L, millisUntilNextLocalMidnight(noonNov29, utc))
    }
}
