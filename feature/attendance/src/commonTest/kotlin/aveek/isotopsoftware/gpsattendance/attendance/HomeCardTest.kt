package aveek.isotopsoftware.gpsattendance.attendance

import aveek.isotopsoftware.gpsattendance.attendance.domain.model.CheckInError
import aveek.isotopsoftware.gpsattendance.attendance.domain.model.Office
import aveek.isotopsoftware.gpsattendance.attendance.domain.usecase.OfficeProximity
import aveek.isotopsoftware.gpsattendance.attendance.presentation.HomeAction
import aveek.isotopsoftware.gpsattendance.attendance.presentation.HomeEffect
import aveek.isotopsoftware.gpsattendance.attendance.presentation.checkInEffect
import aveek.isotopsoftware.gpsattendance.attendance.presentation.reduceIdentityCleared
import aveek.isotopsoftware.gpsattendance.attendance.presentation.reduceIdentityConfirmed
import kotlinx.datetime.TimeZone
import aveek.isotopsoftware.gpsattendance.attendance.presentation.HomeState
import aveek.isotopsoftware.gpsattendance.attendance.presentation.LocationIssue
import aveek.isotopsoftware.gpsattendance.attendance.presentation.PresenceStatus
import aveek.isotopsoftware.gpsattendance.attendance.presentation.reducePresence
import aveek.isotopsoftware.gpsattendance.core.location.GeoPoint
import aveek.isotopsoftware.gpsattendance.core.result.AppResult
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The Home card: what it says, whether it glows green, and what its button does. */
class HomeCardTest {

    private val office = Office("hq", "Head Office", GeoPoint(3.0, 101.0), radiusMeters = 100.0)

    @Test
    fun arrivingAtTheOfficeAsksForIdentityFirst() {
        val state = reducePresence(HomeState(), AppResult.Success(OfficeProximity(office, 40.0)))

        assertEquals(PresenceStatus.AT_OFFICE, state.presence)
        assertEquals("You're at Head Office", state.presenceMessage)
        assertFalse(state.isReadyToCheckIn)
        assertEquals(HomeAction.VERIFY_IDENTITY, state.primaryAction)
    }

    @Test
    fun verifiedAtTheOfficeLightsUpAndEnablesAttend() {
        val state = reducePresence(HomeState(), AppResult.Success(OfficeProximity(office, 40.0)))
            .copy(identityVerified = true)

        assertTrue(state.isReadyToCheckIn)
        assertTrue(state.canCheckIn)
        assertEquals(HomeAction.ATTEND, state.primaryAction)
        assertEquals("Attend", state.primaryActionLabel)
    }

    @Test
    fun awayShowsTheDistanceAndClearsTheIdentityCheck() {
        val verifiedAtOffice = HomeState(presence = PresenceStatus.AT_OFFICE, identityVerified = true)

        val state = reducePresence(verifiedAtOffice, AppResult.Success(OfficeProximity(office, 240.4)))

        assertEquals(PresenceStatus.AWAY, state.presence)
        assertEquals("You're 240 m from Head Office", state.presenceMessage)
        assertFalse(state.identityVerified)
        assertEquals(HomeAction.CHECK_AGAIN, state.primaryAction)
    }

    @Test
    fun locationProblemsOfferTheRightFix() {
        fun actionFor(error: CheckInError) = reducePresence(HomeState(), AppResult.Failure(error)).primaryAction

        assertEquals(HomeAction.ALLOW_LOCATION, actionFor(CheckInError.LocationPermissionDenied))
        assertEquals(HomeAction.ALLOW_LOCATION, actionFor(CheckInError.PreciseLocationRequired))
        assertEquals(HomeAction.TURN_ON_LOCATION, actionFor(CheckInError.LocationServicesOff))
        assertEquals(HomeAction.CHECK_AGAIN, actionFor(CheckInError.MockLocationDetected))
    }

    @Test
    fun preciseLocationIssueSaysSoOnTheButton() {
        val state = reducePresence(HomeState(), AppResult.Failure(CheckInError.PreciseLocationRequired))
        assertEquals(LocationIssue.PRECISE_LOCATION, state.locationIssue)
        assertEquals("Allow precise location", state.primaryActionLabel)
    }

    @Test
    fun noButtonWhileCheckingOrAfterCheckingIn() {
        assertEquals(HomeAction.NO_ACTION, HomeState().primaryAction)
        assertFalse(HomeState().primaryActionEnabled)

        val checkedIn = HomeState(checkedInToday = true, presence = PresenceStatus.AT_OFFICE, identityVerified = true)
        assertEquals(HomeAction.NO_ACTION, checkedIn.primaryAction)
        assertEquals("Checked in", checkedIn.primaryActionLabel)
        assertFalse(checkedIn.isReadyToCheckIn)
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
        val effect = checkInEffect(AppResult.Failure(CheckInError.IdentityNotConfirmed), TimeZone.UTC)
        assertEquals(HomeEffect.RequestIdentityVerification, effect)
    }
}
