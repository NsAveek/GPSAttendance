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
import aveek.isotopsoftware.gpsattendance.attendance.presentation.StatusTone
import aveek.isotopsoftware.gpsattendance.attendance.domain.model.PresenceChange
import aveek.isotopsoftware.gpsattendance.attendance.domain.model.PresenceEvent
import aveek.isotopsoftware.gpsattendance.attendance.presentation.checkInEffect
import aveek.isotopsoftware.gpsattendance.attendance.presentation.checkInMessage
import aveek.isotopsoftware.gpsattendance.attendance.presentation.reduceHome
import aveek.isotopsoftware.gpsattendance.core.result.AppResult
import aveek.isotopsoftware.gpsattendance.core.session.SignedInUser
import aveek.isotopsoftware.gpsattendance.core.time.millisUntilNextLocalMidnight
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import aveek.isotopsoftware.gpsattendance.attendance.presentation.AttendanceText
import aveek.isotopsoftware.gpsattendance.core.text.TextArg
import aveek.isotopsoftware.gpsattendance.core.text.UiText

class HomeReducerTest {

    private val utc = TimeZone.UTC
    private val user = SignedInUser("7", "emp", "Employee Seven", "emp@example.com", null)
    private val noonNov29 = 1_764_417_600_000L // 2025-11-29 12:00 UTC
    private val dayMillis = 24 * 60 * 60 * 1000L
    private val eveningNov29 = noonNov29 + 7 * 60 * 60 * 1000L // 19:00, the "now" for most cases
    private val noonNov30 = noonNov29 + dayMillis

    private val office = Office("hq", "Head Office", GeoPoint(3.0, 101.0), radiusMeters = 100.0)

    private fun event(atMillis: Long) = AttendanceEvent(atMillis, office.location, 5.0, 20.0)
    private fun record(atMillis: Long, checkOutAt: Long? = null) =
        AttendanceRecord("r$atMillis", user.id, office, event(atMillis), checkOutAt?.let { event(it) })

    @Test
    fun checkedInTodayShowsTheTimeAndBlocksAttend() {
        val state = reduceHome(HomeState(), user, listOf(record(noonNov29)), eveningNov29, office, utc)

        assertTrue(state.checkedInToday)
        assertFalse(state.canCheckIn)
        assertEquals(
            UiText(AttendanceText.TODAY_CHECKED_IN, TextArg.Time(noonNov29), TextArg.Plain("Head Office")),
            state.todayStatus,
        )
    }

    @Test
    fun yesterdaysCheckInDoesNotCountAfterMidnight() {
        val yesterday = reduceHome(HomeState(), user, listOf(record(noonNov29)), eveningNov29, office, utc)

        val nextDay = reduceHome(yesterday, user, listOf(record(noonNov29)), noonNov30, office, utc)

        assertFalse(nextDay.checkedInToday)
        // Attend works again once the employee is at the office and verified
        assertTrue(nextDay.copy(presence = PresenceStatus.AT_OFFICE, identityVerified = true).canCheckIn)
        assertEquals(UiText(AttendanceText.TODAY_NOT_CHECKED_IN), nextDay.todayStatus)
    }

    @Test
    fun showsAtMostFiveRecentCheckIns() {
        val records = (0 until 8).map { record(noonNov29 - it * dayMillis) }

        val state = reduceHome(HomeState(), user, records, eveningNov29, office, utc)

        assertEquals(5, state.recentRecords.size)
        assertEquals(UiText(AttendanceText.RECORD_DATE, TextArg.Date(noonNov29)), state.recentRecords.first().dateLabel)
    }

    @Test
    fun outsideOfficeMessageGivesTheDistance() {
        val message = checkInMessage(AppResult.Failure(AttendanceError.OutsideOffice(220.4, 100.0)))
        assertEquals(UiText(AttendanceText.ERROR_OUTSIDE_OFFICE, TextArg.Number(220), TextArg.Number(100)), message)
    }

    @Test
    fun locationServicesOffAsksToOpenLocationSettings() {
        val effect = checkInEffect(AppResult.Failure(AttendanceError.LocationServicesOff))
        assertEquals(HomeEffect.PromptEnableLocationServices, effect)
    }

    @Test
    fun otherFailuresShowAMessage() {
        val effect = checkInEffect(AppResult.Failure(AttendanceError.AlreadyCheckedInToday))
        assertEquals(HomeEffect.ShowMessage(UiText(AttendanceText.ERROR_ALREADY_CHECKED_IN)), effect)
    }

    @Test
    fun nextMidnightIsTwelveHoursAfterNoon() {
        assertEquals(12 * 60 * 60 * 1000L, millisUntilNextLocalMidnight(noonNov29, utc))
    }

    @Test
    fun afterCheckingInCheckoutIsTheAction() {
        val state = reduceHome(HomeState(), user, listOf(record(noonNov29)), eveningNov29, office, utc)

        assertEquals(HomeAction.CHECK_OUT, state.primaryAction)
        assertEquals(UiText(AttendanceText.ACTION_CHECK_OUT), state.primaryActionLabel)
        assertTrue(state.primaryActionEnabled)
    }

    @Test
    fun afterCheckingOutTheCardIsDoneForTheDay() {
        val evening = noonNov29 + 6 * 60 * 60 * 1000L
        val state = reduceHome(
            HomeState(), user, listOf(record(noonNov29, checkOutAt = evening)), eveningNov29, office, utc,
        )

        assertTrue(state.checkedOutToday)
        assertEquals(HomeAction.NO_ACTION, state.primaryAction)
        assertEquals(UiText(AttendanceText.ACTION_DONE_FOR_TODAY), state.primaryActionLabel)
        assertFalse(state.primaryActionEnabled)
        assertEquals(
            UiText(AttendanceText.TODAY_CHECKED_OUT, TextArg.Time(noonNov29), TextArg.Time(evening)),
            state.todayStatus,
        )
        assertEquals(
            UiText(AttendanceText.RECORD_TIME_IN_OUT, TextArg.Time(noonNov29), TextArg.Time(evening)),
            state.recentRecords.first().timeLabel,
        )
    }

    @Test
    fun checkoutDisappearsAtMidnightAndTheFlowStartsAgain() {
        val checkedIn = reduceHome(HomeState(), user, listOf(record(noonNov29)), eveningNov29, office, utc)

        val nextDay = reduceHome(checkedIn, user, listOf(record(noonNov29)), noonNov30, office, utc)

        assertFalse(nextDay.checkedInToday)
        assertFalse(nextDay.canCheckOut)
        assertTrue(nextDay.primaryAction != HomeAction.CHECK_OUT)
    }

    @Test
    fun withoutAnOfficeTheCardAsksToChooseOne() {
        val state = reduceHome(HomeState(), user, emptyList(), eveningNov29, office = null, timeZone = utc)

        assertEquals(PresenceStatus.NO_OFFICE, state.presence)
        assertEquals(HomeAction.CHOOSE_OFFICE, state.primaryAction)
        assertTrue(state.primaryActionEnabled)
        assertEquals("", state.checkInHint)
    }

    @Test
    fun choosingAnOfficeStartsTheLocationCheck() {
        val noOffice = reduceHome(HomeState(), user, emptyList(), eveningNov29, office = null, timeZone = utc)

        val chosen = reduceHome(noOffice, user, emptyList(), eveningNov29, office, utc)

        assertEquals(PresenceStatus.CHECKING, chosen.presence)
        assertEquals("Head Office", chosen.officeName)
        assertEquals(
            UiText(AttendanceText.CHECK_IN_HINT, TextArg.Number(100), TextArg.Plain("Head Office")),
            chosen.checkInHint,
        )
    }

    @Test
    fun checkoutMessages() {
        val evening = noonNov29 + 6 * 60 * 60 * 1000L
        assertEquals(
            HomeEffect.ShowMessage(UiText(AttendanceText.CHECKED_OUT_AT, TextArg.Time(evening))),
            checkOutEffect(AppResult.Success(record(noonNov29, checkOutAt = evening))),
        )
        assertEquals(
            HomeEffect.PromptEnableLocationServices,
            checkOutEffect(AppResult.Failure(AttendanceError.LocationServicesOff)),
        )
        assertEquals(
            HomeEffect.ShowMessage(UiText(AttendanceText.ERROR_PERMISSION_CHECK_OUT)),
            checkOutEffect(AppResult.Failure(AttendanceError.LocationPermissionDenied)),
        )
    }

    @Test
    fun statusFollowsTheDay() {
        val oneThirty = noonNov29 + 90 * 60 * 1000L
        val back = record(noonNov29).copy(
            presence = listOf(
                PresenceEvent(noonNov29 + 30 * 60 * 1000L, PresenceChange.LEFT_OFFICE),
                PresenceEvent(oneThirty, PresenceChange.RETURNED),
            ),
        )
        val inOffice = reduceHome(HomeState(), user, listOf(back), eveningNov29, office, utc)
        assertEquals(StatusTone.IN_OFFICE, inOffice.statusTone)
        assertEquals(UiText(AttendanceText.STATUS_IN_OFFICE_SINCE, TextArg.Time(oneThirty)), inOffice.statusTitle)
        assertEquals(UiText(AttendanceText.STATUS_CHECKED_IN_AT, TextArg.Time(noonNov29)), inOffice.statusDetail)

        val away = back.copy(presence = back.presence + PresenceEvent(oneThirty + 60_000L, PresenceChange.LEFT_OFFICE))
        val awayState = reduceHome(HomeState(), user, listOf(away), eveningNov29, office, utc)
        assertEquals(StatusTone.AWAY, awayState.statusTone)
        assertEquals(UiText(AttendanceText.STATUS_AWAY_SINCE, TextArg.Time(oneThirty + 60_000L)), awayState.statusTitle)

        val evening = noonNov29 + 6 * 60 * 60 * 1000L
        val done = reduceHome(HomeState(), user, listOf(record(noonNov29, checkOutAt = evening)), eveningNov29, office, utc)
        assertEquals(StatusTone.DONE, done.statusTone)
        assertEquals(UiText(AttendanceText.STATUS_CHECKED_OUT_AT, TextArg.Time(evening)), done.statusTitle)
    }

    @Test
    fun beforeCheckInTheStatusIsThePresenceMessage() {
        val ready = HomeState(presence = PresenceStatus.AT_OFFICE, identityVerified = true)
        assertEquals(StatusTone.READY, ready.statusTone)
        assertEquals(UiText(AttendanceText.STATUS_READY), ready.statusTitle)

        val problem = HomeState(presence = PresenceStatus.LOCATION_PROBLEM, presenceMessage = UiText(AttendanceText.PRESENCE_SERVICES_OFF))
        assertEquals(StatusTone.PROBLEM, problem.statusTone)
        assertEquals(UiText(AttendanceText.PRESENCE_SERVICES_OFF), problem.statusTitle)
        assertEquals(StatusTone.NEUTRAL, HomeState().statusTone)
    }
}
