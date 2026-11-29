package aveek.isotopsoftware.gpsattendance.attendance.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import aveek.isotopsoftware.gpsattendance.attendance.domain.model.AttendanceRecord
import aveek.isotopsoftware.gpsattendance.attendance.domain.model.CheckInError
import aveek.isotopsoftware.gpsattendance.attendance.domain.usecase.CheckInUseCase
import aveek.isotopsoftware.gpsattendance.attendance.domain.usecase.CheckOfficeProximityUseCase
import aveek.isotopsoftware.gpsattendance.attendance.domain.usecase.IDENTITY_CONFIRMATION_VALID_MILLIS
import aveek.isotopsoftware.gpsattendance.attendance.domain.usecase.isIdentityConfirmationValid
import aveek.isotopsoftware.gpsattendance.attendance.domain.usecase.OfficeProximity
import aveek.isotopsoftware.gpsattendance.attendance.domain.usecase.GetAssignedOfficeUseCase
import aveek.isotopsoftware.gpsattendance.attendance.domain.usecase.ObserveAttendanceUseCase
import aveek.isotopsoftware.gpsattendance.core.result.AppResult
import aveek.isotopsoftware.gpsattendance.core.session.ObserveSignedInUserUseCase
import aveek.isotopsoftware.gpsattendance.core.session.SignedInUser
import aveek.isotopsoftware.gpsattendance.core.time.AppClock
import aveek.isotopsoftware.gpsattendance.core.time.epochMillisToLocalDateTime
import aveek.isotopsoftware.gpsattendance.core.time.millisUntilNextLocalMidnight
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.roundToInt

private const val RECENT_RECORD_COUNT = 5

// Re-read the date at least this often: timers can run late while the device sleeps
private const val MAX_DATE_CHECK_INTERVAL_MILLIS = 60_000L

/** While Home is visible, re-check the location this often so the card lights up on arrival. */
private const val PRESENCE_POLL_INTERVAL_MILLIS = 30_000L

/** Where the employee is, as last checked while Home was visible. */
enum class PresenceStatus { CHECKING, AT_OFFICE, AWAY, LOCATION_PROBLEM }

/** Why the location couldn't be used; decides which fix the card offers. */
enum class LocationIssue { PERMISSION, PRECISE_LOCATION, SERVICES_OFF, OTHER }

/** What the card's button does right now. Each platform carries it out. */
enum class HomeAction { ATTEND, VERIFY_IDENTITY, CHECK_AGAIN, ALLOW_LOCATION, TURN_ON_LOCATION, NO_ACTION }

/** How a fingerprint / Face ID / screen-lock check ended without success. */
enum class IdentityFailure { CANCELLED, UNAVAILABLE, FAILED }

data class HomeState(
    val userName: String = "",
    val email: String = "",
    val initials: String = "",
    val avatarUrl: String? = null,
    val todayStatus: String = "You haven't checked in today",
    val checkedInToday: Boolean = false,
    val checkInHint: String = "",
    val isCheckingIn: Boolean = false,
    val recentRecords: List<AttendanceRecordUi> = emptyList(),
    val presence: PresenceStatus = PresenceStatus.CHECKING,
    val presenceMessage: String = "Checking your location…",
    val locationIssue: LocationIssue? = null,
    val isRefreshingPresence: Boolean = false,
    val identityVerified: Boolean = false,
    /** When the identity check last succeeded; the check-in rule decides if it is still valid. */
    val identityConfirmedAtMillis: Long? = null,
) {
    /** At the office with identity confirmed: the card glows green and Attend is enabled. */
    val isReadyToCheckIn: Boolean
        get() = !checkedInToday && presence == PresenceStatus.AT_OFFICE && identityVerified

    val canCheckIn: Boolean get() = isReadyToCheckIn && !isCheckingIn

    val primaryAction: HomeAction
        get() = when {
            checkedInToday || presence == PresenceStatus.CHECKING -> HomeAction.NO_ACTION
            presence == PresenceStatus.LOCATION_PROBLEM -> when (locationIssue) {
                LocationIssue.PERMISSION, LocationIssue.PRECISE_LOCATION -> HomeAction.ALLOW_LOCATION
                LocationIssue.SERVICES_OFF -> HomeAction.TURN_ON_LOCATION
                LocationIssue.OTHER, null -> HomeAction.CHECK_AGAIN
            }
            presence == PresenceStatus.AWAY -> HomeAction.CHECK_AGAIN
            !identityVerified -> HomeAction.VERIFY_IDENTITY
            else -> HomeAction.ATTEND
        }

    val primaryActionLabel: String
        get() = when (primaryAction) {
            HomeAction.ATTEND -> "Attend"
            HomeAction.VERIFY_IDENTITY -> "Verify it's you"
            HomeAction.CHECK_AGAIN -> "Check again"
            HomeAction.ALLOW_LOCATION ->
                if (locationIssue == LocationIssue.PRECISE_LOCATION) "Allow precise location" else "Allow location"
            HomeAction.TURN_ON_LOCATION -> "Turn on location"
            HomeAction.NO_ACTION -> if (checkedInToday) "Checked in" else "Attend"
        }

    val primaryActionEnabled: Boolean
        get() = primaryAction != HomeAction.NO_ACTION && !isCheckingIn && !isRefreshingPresence
}

sealed interface HomeIntent {
    /** Home became visible (app in front): start checking the location. */
    data object ScreenVisible : HomeIntent

    /** Home is no longer visible: stop checking the location. */
    data object ScreenHidden : HomeIntent

    data object RefreshPresence : HomeIntent
    data object VerifyIdentity : HomeIntent
    data object IdentityVerified : HomeIntent
    data class IdentityNotVerified(val reason: IdentityFailure) : HomeIntent
    data object CheckIn : HomeIntent
}

sealed interface HomeEffect {
    data class ShowMessage(val message: String) : HomeEffect

    /** Location services are off: ask the user to open the device's location settings. */
    data object PromptEnableLocationServices : HomeEffect

    /** Show the platform's fingerprint / Face ID sheet, then send the result as an intent. */
    data object RequestIdentityVerification : HomeEffect
}

/**
 * Home screen (MVI). While Home is visible it checks the employee's location; on arrival at the
 * office it asks for fingerprint / Face ID, and only then enables Attend. Check-in itself checks
 * the location again.
 */
class HomeViewModel(
    observeSignedInUser: ObserveSignedInUserUseCase,
    observeAttendance: ObserveAttendanceUseCase,
    private val checkInUseCase: CheckInUseCase,
    private val checkOfficeProximity: CheckOfficeProximityUseCase,
    private val getAssignedOffice: GetAssignedOfficeUseCase,
    private val clock: AppClock,
    private val timeZone: TimeZone = TimeZone.currentSystemDefault(),
) : ViewModel() {

    private val mutableState = MutableStateFlow(HomeState())
    val state: StateFlow<HomeState> = mutableState.asStateFlow()

    private val effectChannel = Channel<HomeEffect>(Channel.BUFFERED)
    val effects: Flow<HomeEffect> = effectChannel.receiveAsFlow()

    private var presenceJob: Job? = null
    private var identityExpiryJob: Job? = null

    // Location is only checked while Home is on screen
    private var isScreenVisible = false

    init {
        viewModelScope.launch {
            // The date is an input too, so "today" rolls over at midnight while the app stays open
            combine(observeSignedInUser(), observeAttendance(), currentDate()) { user, records, today ->
                Triple(user, records, today)
            }.collect { (user, records, today) ->
                mutableState.update { reduceHome(it, user, records, today, timeZone) }
            }
        }
        viewModelScope.launch {
            try {
                getAssignedOffice()?.let { office ->
                    mutableState.update {
                        it.copy(checkInHint = "Attend unlocks within ${office.radiusMeters.roundToInt()} m of ${office.name}.")
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // The hint is optional; the card still works without it
            }
        }
    }

    /** Emits the local date now and again whenever it changes. */
    private fun currentDate() = flow {
        while (true) {
            val now = clock.nowMillis()
            emit(epochMillisToLocalDateTime(now, timeZone).date)
            delay(minOf(millisUntilNextLocalMidnight(now, timeZone), MAX_DATE_CHECK_INTERVAL_MILLIS))
        }
    }.distinctUntilChanged()

    fun onIntent(intent: HomeIntent) {
        when (intent) {
            HomeIntent.ScreenVisible -> {
                isScreenVisible = true
                clearStaleIdentity()
                startPresenceUpdates(showProgress = mutableState.value.presence == PresenceStatus.CHECKING)
            }
            HomeIntent.ScreenHidden -> {
                isScreenVisible = false
                stopPresenceUpdates()
            }
            HomeIntent.RefreshPresence -> startPresenceUpdates(showProgress = true)
            HomeIntent.VerifyIdentity -> effectChannel.trySend(HomeEffect.RequestIdentityVerification)
            HomeIntent.IdentityVerified -> onIdentityVerified()
            is HomeIntent.IdentityNotVerified -> onIdentityNotVerified(intent.reason)
            HomeIntent.CheckIn -> checkIn()
        }
    }

    /**
     * Checks now, then keeps checking every 30 s while the employee is away or at the office.
     * Only the first check shows progress; background re-checks don't disturb the card.
     */
    private fun startPresenceUpdates(showProgress: Boolean) {
        presenceJob?.cancel()
        // Cleared before launching: on Main.immediate the new job starts running before it is
        // assigned, and must not mistake itself for a replaced job
        presenceJob = null
        if (!isScreenVisible) return
        presenceJob = viewModelScope.launch {
            var firstCheck = true
            while (!mutableState.value.checkedInToday) {
                refreshPresence(showProgress = showProgress && firstCheck)
                firstCheck = false
                val presence = mutableState.value.presence
                // A location problem needs the user to act first (permission, settings)
                if (presence != PresenceStatus.AWAY && presence != PresenceStatus.AT_OFFICE) break
                delay(PRESENCE_POLL_INTERVAL_MILLIS)
            }
        }
    }

    private fun stopPresenceUpdates() {
        presenceJob?.cancel()
        presenceJob = null
        mutableState.update { it.copy(isRefreshingPresence = false) }
    }

    private suspend fun refreshPresence(showProgress: Boolean) {
        if (showProgress) mutableState.update { it.copy(isRefreshingPresence = true) }
        val result = try {
            checkOfficeProximity()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AppResult.Failure(CheckInError.LocationUnavailable)
        } finally {
            // A replaced check must not clear the progress of the check that replaced it
            if (presenceJob == null || presenceJob === currentCoroutineContext()[Job]) {
                mutableState.update { it.copy(isRefreshingPresence = false) }
            }
        }
        val before = mutableState.value.presence
        mutableState.update { reducePresence(it, result) }
        val after = mutableState.value
        // Ask for fingerprint / Face ID automatically only on arrival. Re-asking on every visit
        // would loop when the PIN screen covers Home and the user cancels it.
        if (before != PresenceStatus.AT_OFFICE && after.presence == PresenceStatus.AT_OFFICE &&
            !after.identityVerified && !after.checkedInToday
        ) {
            effectChannel.trySend(HomeEffect.RequestIdentityVerification)
        }
    }

    private fun onIdentityVerified() {
        mutableState.update { reduceIdentityConfirmed(it, clock.nowMillis()) }
        // Display only: the check-in rule itself rejects a stale confirmation
        identityExpiryJob?.cancel()
        identityExpiryJob = viewModelScope.launch {
            delay(IDENTITY_CONFIRMATION_VALID_MILLIS)
            mutableState.update { reduceIdentityCleared(it) }
        }
    }

    private fun onIdentityNotVerified(reason: IdentityFailure) {
        mutableState.update { reduceIdentityCleared(it) }
        val message = when (reason) {
            IdentityFailure.CANCELLED -> null
            IdentityFailure.UNAVAILABLE -> "Set up a fingerprint, Face ID or screen lock on this device to check in."
            IdentityFailure.FAILED -> "Couldn't confirm it's you. Please try again."
        }
        message?.let { effectChannel.trySend(HomeEffect.ShowMessage(it)) }
    }

    /**
     * The confirmation timer can run late while the device sleeps; never show a stale "ready" card.
     * @return true when a stale confirmation was cleared
     */
    private fun clearStaleIdentity(): Boolean {
        val confirmedAt = mutableState.value.identityConfirmedAtMillis ?: return false
        if (isIdentityConfirmationValid(confirmedAt, clock.nowMillis())) return false
        identityExpiryJob?.cancel()
        mutableState.update { reduceIdentityCleared(it) }
        return true
    }

    private fun checkIn() {
        if (clearStaleIdentity()) {
            // Tapped Attend with an expired confirmation: ask again straight away
            if (mutableState.value.presence == PresenceStatus.AT_OFFICE) {
                effectChannel.trySend(HomeEffect.RequestIdentityVerification)
            }
            return
        }
        if (!mutableState.value.canCheckIn) return
        mutableState.update { it.copy(isCheckingIn = true) }
        viewModelScope.launch {
            var succeeded = false
            var identityRejected = false
            val effect = try {
                val result = checkInUseCase(mutableState.value.identityConfirmedAtMillis)
                succeeded = result is AppResult.Success
                identityRejected = result is AppResult.Failure && result.error == CheckInError.IdentityNotConfirmed
                checkInEffect(result, timeZone)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Unexpected failure (for example from a real location or backend call)
                HomeEffect.ShowMessage("Couldn't record attendance. Please try again.")
            } finally {
                mutableState.update { it.copy(isCheckingIn = false) }
            }
            if (identityRejected) {
                // Too old a confirmation: drop the green state before asking again
                identityExpiryJob?.cancel()
                mutableState.update { reduceIdentityCleared(it) }
            }
            effectChannel.send(effect)
            if (succeeded) {
                stopPresenceUpdates()
                identityExpiryJob?.cancel()
                mutableState.update { reduceIdentityCleared(it) }
            } else if (!identityRejected) {
                // The location may have changed; show the latest on the card (if Home is still shown)
                startPresenceUpdates(showProgress = false)
            }
        }
    }
}

internal fun reduceHome(
    state: HomeState,
    user: SignedInUser?,
    records: List<AttendanceRecord>,
    today: LocalDate,
    timeZone: TimeZone,
): HomeState {
    val todayRecord = records.firstOrNull {
        epochMillisToLocalDateTime(it.checkedInAtMillis, timeZone).date == today
    }
    return state.copy(
        userName = user?.displayName.orEmpty(),
        email = user?.email.orEmpty(),
        initials = user?.initials.orEmpty(),
        avatarUrl = user?.avatarUrl,
        checkedInToday = todayRecord != null,
        todayStatus = if (todayRecord == null) {
            "You haven't checked in today"
        } else {
            "Checked in at ${AttendanceFormatter.timeLabel(todayRecord.checkedInAtMillis, timeZone)} · ${todayRecord.officeName}"
        },
        recentRecords = records.take(RECENT_RECORD_COUNT).map { AttendanceFormatter.toUi(it, timeZone) },
    )
}

/** What the screen should do after a check-in attempt. */
internal fun checkInEffect(
    result: AppResult<AttendanceRecord, CheckInError>,
    timeZone: TimeZone,
): HomeEffect = when {
    result is AppResult.Failure && result.error == CheckInError.LocationServicesOff ->
        HomeEffect.PromptEnableLocationServices
    // The confirmation expired: ask for fingerprint / Face ID again instead of a dead-end message
    result is AppResult.Failure && result.error == CheckInError.IdentityNotConfirmed ->
        HomeEffect.RequestIdentityVerification
    else -> HomeEffect.ShowMessage(checkInMessage(result, timeZone))
}

internal fun checkInMessage(
    result: AppResult<AttendanceRecord, CheckInError>,
    timeZone: TimeZone,
): String = when (result) {
    is AppResult.Success ->
        "Checked in at ${AttendanceFormatter.timeLabel(result.value.checkedInAtMillis, timeZone)}"
    is AppResult.Failure -> when (val error = result.error) {
        CheckInError.NotSignedIn -> "Sign in to record attendance."
        CheckInError.IdentityNotConfirmed -> "Confirm it's you again to check in."
        CheckInError.AlreadyCheckedInToday -> "You've already checked in today."
        CheckInError.LocationPermissionDenied -> "Allow location access to check in."
        CheckInError.LocationUnavailable -> "Couldn't get your location. Move near a window or outside and try again."
        CheckInError.PreciseLocationRequired -> "Turn on Precise location for this app to check in."
        CheckInError.LocationServicesOff -> "Turn on Location in your device settings to check in."
        CheckInError.MockLocationDetected -> "Turn off mock-location apps to check in."
        is CheckInError.LocationTooImprecise ->
            "Your location is only accurate to ${error.accuracyMeters.roundToInt()} m. " +
                "Move near a window or outside and try again."
        is CheckInError.OutsideOffice ->
            "You're ${error.distanceMeters.roundToInt()} m from the office. " +
                "Move within ${error.radiusMeters.roundToInt()} m to check in."
    }
}

/** Updates the card from a location check. Leaving the office clears the identity check. */
internal fun reducePresence(
    state: HomeState,
    result: AppResult<OfficeProximity, CheckInError>,
): HomeState = when (result) {
    is AppResult.Success -> {
        val proximity = result.value
        if (proximity.isWithinRadius) {
            state.copy(
                presence = PresenceStatus.AT_OFFICE,
                presenceMessage = "You're at ${proximity.office.name}",
                locationIssue = null,
            )
        } else {
            reduceIdentityCleared(state).copy(
                presence = PresenceStatus.AWAY,
                presenceMessage = "You're ${proximity.distanceMeters.roundToInt()} m from ${proximity.office.name}",
                locationIssue = null,
            )
        }
    }
    is AppResult.Failure -> {
        val (issue, message) = when (val error = result.error) {
            CheckInError.LocationPermissionDenied ->
                LocationIssue.PERMISSION to "Allow location access so the app can confirm you're at the office."
            CheckInError.PreciseLocationRequired ->
                LocationIssue.PRECISE_LOCATION to "Allow precise location so the app can confirm you're at the office."
            CheckInError.LocationServicesOff -> LocationIssue.SERVICES_OFF to "Location is turned off on this device."
            CheckInError.MockLocationDetected -> LocationIssue.OTHER to "Turn off mock-location apps to check in."
            is CheckInError.LocationTooImprecise -> LocationIssue.OTHER to
                "Your location is only accurate to ${error.accuracyMeters.roundToInt()} m. Move near a window or outside."
            CheckInError.LocationUnavailable ->
                LocationIssue.OTHER to "Couldn't get your location. Move near a window or outside."
            CheckInError.NotSignedIn -> LocationIssue.OTHER to "Sign in to record attendance."
            // Not produced by the proximity check; listed only so the `when` stays exhaustive
            CheckInError.IdentityNotConfirmed -> LocationIssue.OTHER to "Confirm it's you to check in."
            CheckInError.AlreadyCheckedInToday -> LocationIssue.OTHER to "You've already checked in today."
            is CheckInError.OutsideOffice -> LocationIssue.OTHER to
                "You're ${error.distanceMeters.roundToInt()} m from the office."
        }
        reduceIdentityCleared(state).copy(
            presence = PresenceStatus.LOCATION_PROBLEM,
            locationIssue = issue,
            presenceMessage = message,
        )
    }
}

internal fun reduceIdentityConfirmed(state: HomeState, nowMillis: Long): HomeState =
    state.copy(identityVerified = true, identityConfirmedAtMillis = nowMillis)

internal fun reduceIdentityCleared(state: HomeState): HomeState =
    state.copy(identityVerified = false, identityConfirmedAtMillis = null)
