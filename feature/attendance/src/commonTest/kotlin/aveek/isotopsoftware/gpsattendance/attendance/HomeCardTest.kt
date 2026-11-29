package aveek.isotopsoftware.gpsattendance.attendance

import aveek.isotopsoftware.gpsattendance.attendance.domain.model.AttendanceError
import aveek.isotopsoftware.gpsattendance.attendance.domain.model.Office
import aveek.isotopsoftware.gpsattendance.attendance.domain.usecase.OfficeProximity
import aveek.isotopsoftware.gpsattendance.attendance.presentation.HomeAction
import aveek.isotopsoftware.gpsattendance.attendance.presentation.HomeEffect
import aveek.isotopsoftware.gpsattendance.attendance.presentation.checkInEffect
import aveek.isotopsoftware.gpsattendance.attendance.presentation.reduceIdentityCleared
import aveek.isotopsoftware.gpsattendance.attendance.presentation.reduceIdentityConfirmed
import aveek.isotopsoftware.gpsattendance.attendance.presentation.HomeState
import aveek.isotopsoftware.gpsattendance.attendance.presentation.LocationIssue
import aveek.isotopsoftware.gpsattendance.attendance.presentation.PresenceStatus
import aveek.isotopsoftware.gpsattendance.attendance.presentation.reducePresence
import aveek.isotopsoftware.gpsattendance.core.location.GeoPoint
import aveek.isotopsoftware.gpsattendance.core.location.LocationFix
import aveek.isotopsoftware.gpsattendance.core.result.AppResult
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import aveek.isotopsoftware.gpsattendance.attendance.presentation.AttendanceText
import aveek.isotopsoftware.gpsattendance.core.text.TextArg
import aveek.isotopsoftware.gpsattendance.core.text.UiText

/** The Home card: what it says, whether it glows green, and what its button does. */
class HomeCardTest {

    private val office = Office("hq", "Head Office", GeoPoint(3.0, 101.0), radiusMeters = 100.0)
    private val fix = LocationFix(office.location, accuracyMeters = 10.0, isSimulated = false)

    @Test
    fun arrivingAtTheOfficeAsksForIdentityFirst() {
        val state = reducePresence(HomeState(), AppResult.Success(OfficeProximity(office, 40.0, fix)))

        assertEquals(PresenceStatus.AT_OFFICE, state.presence)
        assertEquals(UiText(AttendanceText.PRESENCE_AT_OFFICE, TextArg.Plain("Head Office")), state.presenceMessage)
        assertFalse(state.isReadyToCheckIn)
        assertEquals(HomeAction.VERIFY_IDENTITY, state.primaryAction)
    }

    @Test
    fun verifiedAtTheOfficeLightsUpAndEnablesAttend() {
        val state = reducePresence(HomeState(), AppResult.Success(OfficeProximity(office, 40.0, fix)))
            .copy(identityVerified = true)

        assertTrue(state.isReadyToCheckIn)
        assertTrue(state.canCheckIn)
        assertEquals(HomeAction.ATTEND, state.primaryAction)
        assertEquals(UiText(AttendanceText.ACTION_ATTEND), state.primaryActionLabel)
    }

    @Test
    fun awayShowsTheDistanceAndClearsTheIdentityCheck() {
        val verifiedAtOffice = HomeState(presence = PresenceStatus.AT_OFFICE, identityVerified = true)

        val state = reducePresence(verifiedAtOffice, AppResult.Success(OfficeProximity(office, 240.4, fix)))

        assertEquals(PresenceStatus.AWAY, state.presence)
        assertEquals(
            UiText(AttendanceText.PRESENCE_AWAY, TextArg.Number(240), TextArg.Plain("Head Office")),
            state.presenceMessage,
        )
        assertFalse(state.identityVerified)
        assertEquals(HomeAction.CHECK_AGAIN, state.primaryAction)
    }

    @Test
    fun locationProblemsOfferTheRightFix() {
        fun actionFor(error: AttendanceError) = reducePresence(HomeState(), AppResult.Failure(error)).primaryAction

        assertEquals(HomeAction.ALLOW_LOCATION, actionFor(AttendanceError.LocationPermissionDenied))
        assertEquals(HomeAction.ALLOW_LOCATION, actionFor(AttendanceError.PreciseLocationRequired))
        assertEquals(HomeAction.TURN_ON_LOCATION, actionFor(AttendanceError.LocationServicesOff))
        assertEquals(HomeAction.CHECK_AGAIN, actionFor(AttendanceError.MockLocationDetected))
    }

    @Test
    fun preciseLocationIssueSaysSoOnTheButton() {
        val state = reducePresence(HomeState(), AppResult.Failure(AttendanceError.PreciseLocationRequired))
        assertEquals(LocationIssue.PRECISE_LOCATION, state.locationIssue)
        assertEquals(UiText(AttendanceText.ACTION_ALLOW_PRECISE_LOCATION), state.primaryActionLabel)
    }

    @Test
    fun noButtonWhileCheckingAndCheckoutAfterCheckingIn() {
        assertEquals(HomeAction.NO_ACTION, HomeState().primaryAction)
        assertFalse(HomeState().primaryActionEnabled)

        val checkedIn = HomeState(checkedInToday = true, presence = PresenceStatus.AT_OFFICE, identityVerified = true)
        assertEquals(HomeAction.CHECK_OUT, checkedIn.primaryAction)
        assertTrue(checkedIn.primaryActionEnabled)
        assertFalse(checkedIn.isReadyToCheckIn)
        assertFalse(checkedIn.copy(isCheckingOut = true).primaryActionEnabled)
    }

    @Test
    fun noOfficeFromTheLocationCheckAsksToChooseOne() {
        val state = reducePresence(
            HomeState(presence = PresenceStatus.AT_OFFICE, identityVerified = true),
            AppResult.Failure(AttendanceError.NoOfficeSelected),
        )
        assertEquals(PresenceStatus.NO_OFFICE, state.presence)
        assertFalse(state.identityVerified)
        assertEquals(HomeAction.CHOOSE_OFFICE, state.primaryAction)
    }

    @Test
    fun confirmingIdentityRecordsWhenAndClearingRemovesIt() {
        val atOffice = HomeState(presence = PresenceStatus.AT_OFFICE)

        val confirmed = reduceIdentityConfirmed(atOffice, nowMillis = 1_000L)
        assertTrue(confirmed.identityVerified)
        assertEquals(1_000L, confirmed.identityConfirmedAtMillis)
        assertEquals(HomeAction.ATTEND, confirmed.primaryAction)

        val cleared = reduceIdentityCleared(confirmed)
        assertFalse(cleared.identityVerified)
        assertEquals(null, cleared.identityConfirmedAtMillis)
        assertEquals(HomeAction.VERIFY_IDENTITY, cleared.primaryAction)
    }

    @Test
    fun expiredConfirmationAsksForIdentityAgain() {
        val effect = checkInEffect(AppResult.Failure(AttendanceError.IdentityNotConfirmed))
        assertEquals(HomeEffect.RequestIdentityVerification, effect)
    }
}
