package aveek.isotopsoftware.gpsattendance.attendance.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import aveek.isotopsoftware.gpsattendance.attendance.domain.model.AttendanceError
import aveek.isotopsoftware.gpsattendance.attendance.domain.model.AttendanceRecord
import aveek.isotopsoftware.gpsattendance.attendance.domain.model.Office
import aveek.isotopsoftware.gpsattendance.attendance.domain.recordOn
import aveek.isotopsoftware.gpsattendance.attendance.domain.usecase.CheckInUseCase
import aveek.isotopsoftware.gpsattendance.attendance.domain.usecase.CheckOfficeProximityUseCase
import aveek.isotopsoftware.gpsattendance.attendance.domain.usecase.CheckOutUseCase
import aveek.isotopsoftware.gpsattendance.attendance.domain.usecase.IDENTITY_CONFIRMATION_VALID_MILLIS
import aveek.isotopsoftware.gpsattendance.attendance.domain.usecase.ObserveAttendanceUseCase
import aveek.isotopsoftware.gpsattendance.attendance.domain.usecase.ObserveSelectedOfficeUseCase
import aveek.isotopsoftware.gpsattendance.attendance.domain.usecase.OfficeProximity
import aveek.isotopsoftware.gpsattendance.attendance.domain.usecase.isIdentityConfirmationValid
import aveek.isotopsoftware.gpsattendance.core.result.AppResult
import aveek.isotopsoftware.gpsattendance.core.session.ObserveSignedInUserUseCase
import aveek.isotopsoftware.gpsattendance.core.session.SignedInUser
import aveek.isotopsoftware.gpsattendance.core.time.AppClock
import aveek.isotopsoftware.gpsattendance.core.time.epochMillisToLocalDateTime
import aveek.isotopsoftware.gpsattendance.core.time.millisUntilNextLocalMidnight
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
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

private const val CHECKING_LOCATION_MESSAGE = "Checking your location…"
private const val NO_OFFICE_MESSAGE = "Choose your office in Settings to start checking in."

/** Where the employee is, as last checked while Home was visible. */
enum class PresenceStatus { CHECKING, NO_OFFICE, AT_OFFICE, AWAY, LOCATION_PROBLEM }

/** Why the location couldn't be used; decides which fix the card offers. */
enum class LocationIssue { PERMISSION, PRECISE_LOCATION, SERVICES_OFF, OTHER }

/** What the card's button does right now. Each platform carries it out. */
enum class HomeAction {
    ATTEND,
    CHECK_OUT,
    VERIFY_IDENTITY,
    CHECK_AGAIN,
    ALLOW_LOCATION,
    TURN_ON_LOCATION,

    /** Open the office picker (Profile › Settings › Office). */
    CHOOSE_OFFICE,
    NO_ACTION,
}

/** How a fingerprint / Face ID / screen-lock check ended without success. */
enum class IdentityFailure { CANCELLED, UNAVAILABLE, FAILED }

data class HomeState(
    val userName: String = "",
    val email: String = "",
    val initials: String = "",
    val avatarUrl: String? = null,
    val officeName: String? = null,
    val todayStatus: String = "You haven't checked in today",
    val checkedInToday: Boolean = false,
    /** Checked out of today's record; the card is done until midnight. */
    val checkedOutToday: Boolean = false,
    val checkInHint: String = "",
    val isCheckingIn: Boolean = false,
    val isCheckingOut: Boolean = false,
    val recentRecords: List<AttendanceRecordUi> = emptyList(),
    val presence: PresenceStatus = PresenceStatus.CHECKING,
    val presenceMessage: String = CHECKING_LOCATION_MESSAGE,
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

    /** Checked in and not yet out: Checkout is enabled until midnight. */
    val canCheckOut: Boolean get() = checkedInToday && !checkedOutToday && !isCheckingOut

    val primaryAction: HomeAction
        get() = when {
            checkedOutToday -> HomeAction.NO_ACTION
            checkedInToday -> HomeAction.CHECK_OUT
            presence == PresenceStatus.NO_OFFICE -> HomeAction.CHOOSE_OFFICE
            presence == PresenceStatus.CHECKING -> HomeAction.NO_ACTION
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
            HomeAction.CHECK_OUT -> "Check out"
            HomeAction.VERIFY_IDENTITY -> "Verify it's you"
            HomeAction.CHECK_AGAIN -> "Check again"
            HomeAction.ALLOW_LOCATION ->
                if (locationIssue == LocationIssue.PRECISE_LOCATION) "Allow precise location" else "Allow location"
            HomeAction.TURN_ON_LOCATION -> "Turn on location"
            HomeAction.CHOOSE_OFFICE -> "Choose office"
            HomeAction.NO_ACTION -> if (checkedOutToday) "Done for today" else "Attend"
        }

    val primaryActionEnabled: Boolean
        get() = when (primaryAction) {
            HomeAction.NO_ACTION -> false
            HomeAction.CHECK_OUT -> canCheckOut
            HomeAction.CHOOSE_OFFICE -> true
            else -> !isCheckingIn && !isRefreshingPresence
        }

    /** A request is running: the button shows progress instead of its label. */
    val isBusy: Boolean get() = isCheckingIn || isCheckingOut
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

    /** Sent after the employee confirms the platform's "Check out now?" dialog. */
    data object CheckOut : HomeIntent
}

sealed interface HomeEffect {
    data class ShowMessage(val message: String) : HomeEffect

    /** Location services are off: ask the user to open the device's location settings. */
    data object PromptEnableLocationServices : HomeEffect

    /** Show the platform's fingerprint / Face ID sheet, then send the result as an intent. */
    data object RequestIdentityVerification : HomeEffect
}

/**
 * Home screen (MVI). While Home is visible it checks the employee's location against the office
 * they chose; on arrival it asks for fingerprint / Face ID, and only then enables Attend. After the
 * check-in, Checkout is enabled until the employee checks out or the day ends at midnight, when
 * the card starts over.
 */
class HomeViewModel(
    observeSignedInUser: ObserveSignedInUserUseCase,
    observeAttendance: ObserveAttendanceUseCase,
    observeSelectedOffice: ObserveSelectedOfficeUseCase,
    private val checkInUseCase: CheckInUseCase,
    private val checkOutUseCase: CheckOutUseCase,
    private val checkOfficeProximity: CheckOfficeProximityUseCase,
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

    private var lastOfficeId: String? = null

    init {
        viewModelScope.launch {
            // The date is an input too, so "today" rolls over at midnight while the app stays open
            combine(
                observeSignedInUser(),
                observeAttendance(),
                currentDate(),
                observeSelectedOffice(),
            ) { user, records, today, office -> HomeInputs(user, records, today, office) }
                .collect { inputs ->
                    val before = mutableState.value
                    mutableState.update { reduceHome(it, inputs.user, inputs.records, inputs.today, inputs.office, timeZone) }
                    val after = mutableState.value
                    // A new day (Checkout gone) or a different office: start the location checks over
                    val dayRestarted = before.checkedInToday && !after.checkedInToday
                    val officeChanged = inputs.office?.id != lastOfficeId
                    lastOfficeId = inputs.office?.id
                    // Signing out also clears the office; Home is going away, so don't check again
                    if (inputs.user != null && (dayRestarted || officeChanged)) restartPresence()
                }
        }
    }

    private data class HomeInputs(
        val user: SignedInUser?,
        val records: List<AttendanceRecord>,
        val today: LocalDate,
        val office: Office?,
    )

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
            HomeIntent.CheckOut -> checkOut()
        }
    }

    /** Forget the last location result and the identity check, then check again if on screen. */
    private fun restartPresence() {
        identityExpiryJob?.cancel()
        mutableState.update {
            if (it.checkedInToday || it.presence == PresenceStatus.NO_OFFICE) {
                it
            } else {
                reduceIdentityCleared(it).copy(
                    presence = PresenceStatus.CHECKING,
                    presenceMessage = CHECKING_LOCATION_MESSAGE,
                    locationIssue = null,
                )
            }
        }
        startPresenceUpdates(showProgress = true)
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
                // A location problem or a missing office needs the user to act first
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
            AppResult.Failure(AttendanceError.LocationUnavailable)
        } finally {
            // A replaced check must not clear the progress of the check that replaced it
            if (presenceJob == null || presenceJob === currentCoroutineContext()[Job]) {
                mutableState.update { it.copy(isRefreshingPresence = false) }
            }
        }
        // Checked in meanwhile (the result is stale) or the check was replaced
        if (mutableState.value.checkedInToday) return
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
                identityRejected = result is AppResult.Failure && result.error == AttendanceError.IdentityNotConfirmed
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

    private fun checkOut() {
        if (!mutableState.value.canCheckOut) return
        mutableState.update { it.copy(isCheckingOut = true) }
        viewModelScope.launch {
            val effect = try {
                checkOutEffect(checkOutUseCase(), timeZone)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                HomeEffect.ShowMessage("Couldn't check out. Please try again.")
            } finally {
                mutableState.update { it.copy(isCheckingOut = false) }
            }
            effectChannel.send(effect)
        }
    }
}

internal fun reduceHome(
    state: HomeState,
    user: SignedInUser?,
    records: List<AttendanceRecord>,
    today: LocalDate,
    office: Office?,
    timeZone: TimeZone,
): HomeState {
    val todayRecord = records.recordOn(today, timeZone)
    val withPresence = when {
        office == null -> reduceIdentityCleared(state).copy(
            presence = PresenceStatus.NO_OFFICE,
            presenceMessage = NO_OFFICE_MESSAGE,
            locationIssue = null,
        )
        // An office was just chosen: the next location check decides where the employee is
        state.presence == PresenceStatus.NO_OFFICE -> state.copy(
            presence = PresenceStatus.CHECKING,
            presenceMessage = CHECKING_LOCATION_MESSAGE,
        )
        else -> state
    }
    return withPresence.copy(
        userName = user?.displayName.orEmpty(),
        email = user?.email.orEmpty(),
        initials = user?.initials.orEmpty(),
        avatarUrl = user?.avatarUrl,
        officeName = office?.name,
        checkInHint = office?.let { "Attend unlocks within ${it.radiusMeters.roundToInt()} m of ${it.name}." }.orEmpty(),
        checkedInToday = todayRecord != null,
        checkedOutToday = todayRecord?.isCheckedOut == true,
        todayStatus = todayStatus(todayRecord, timeZone),
        recentRecords = records.take(RECENT_RECORD_COUNT).map { AttendanceFormatter.toUi(it, timeZone) },
    )
}

private fun todayStatus(record: AttendanceRecord?, timeZone: TimeZone): String {
    if (record == null) return "You haven't checked in today"
    val checkIn = AttendanceFormatter.timeLabel(record.checkedInAtMillis, timeZone)
    val checkOut = record.checkOut ?: return "Checked in at $checkIn · ${record.office.name}"
    return "Checked in at $checkIn · Checked out at ${AttendanceFormatter.timeLabel(checkOut.atMillis, timeZone)}"
}

/** What the screen should do after a check-in attempt. */
internal fun checkInEffect(
    result: AppResult<AttendanceRecord, AttendanceError>,
    timeZone: TimeZone,
): HomeEffect = when {
    result is AppResult.Failure && result.error == AttendanceError.LocationServicesOff ->
        HomeEffect.PromptEnableLocationServices
    // The confirmation expired: ask for fingerprint / Face ID again instead of a dead-end message
    result is AppResult.Failure && result.error == AttendanceError.IdentityNotConfirmed ->
        HomeEffect.RequestIdentityVerification
    else -> HomeEffect.ShowMessage(checkInMessage(result, timeZone))
}

internal fun checkInMessage(
    result: AppResult<AttendanceRecord, AttendanceError>,
    timeZone: TimeZone,
): String = when (result) {
    is AppResult.Success ->
        "Checked in at ${AttendanceFormatter.timeLabel(result.value.checkedInAtMillis, timeZone)}"
    is AppResult.Failure -> attendanceErrorMessage(result.error, action = "check in")
}

/** What the screen should do after a check-out attempt. */
internal fun checkOutEffect(
    result: AppResult<AttendanceRecord, AttendanceError>,
    timeZone: TimeZone,
): HomeEffect = when (result) {
    is AppResult.Success -> HomeEffect.ShowMessage(
        result.value.checkOut?.let { "Checked out at ${AttendanceFormatter.timeLabel(it.atMillis, timeZone)}" }
            ?: "Checked out"
    )
    is AppResult.Failure ->
        if (result.error == AttendanceError.LocationServicesOff) {
            HomeEffect.PromptEnableLocationServices
        } else {
            HomeEffect.ShowMessage(attendanceErrorMessage(result.error, action = "check out"))
        }
}

/** @param action "check in" or "check out", to finish sentences such as "Allow location access to …". */
internal fun attendanceErrorMessage(error: AttendanceError, action: String): String = when (error) {
    AttendanceError.NotSignedIn -> "Sign in to record attendance."
    AttendanceError.NoOfficeSelected -> "Choose your office in Settings to $action."
    AttendanceError.OfficesUnavailable -> "Couldn't load the offices. Please try again."
    AttendanceError.IdentityNotConfirmed -> "Confirm it's you again to $action."
    AttendanceError.AlreadyCheckedInToday -> "You've already checked in today."
    AttendanceError.NotCheckedInToday -> "Check in first. Check-out resets at midnight."
    AttendanceError.AlreadyCheckedOutToday -> "You've already checked out today."
    AttendanceError.LocationPermissionDenied -> "Allow location access to $action."
    AttendanceError.LocationUnavailable -> "Couldn't get your location. Move near a window or outside and try again."
    AttendanceError.PreciseLocationRequired -> "Turn on Precise location for this app to $action."
    AttendanceError.LocationServicesOff -> "Turn on Location in your device settings to $action."
    AttendanceError.MockLocationDetected -> "Turn off mock-location apps to $action."
    is AttendanceError.LocationTooImprecise ->
        "Your location is only accurate to ${error.accuracyMeters.roundToInt()} m. " +
            "Move near a window or outside and try again."
    is AttendanceError.OutsideOffice ->
        "You're ${error.distanceMeters.roundToInt()} m from the office. " +
            "Move within ${error.radiusMeters.roundToInt()} m to $action."
}

/** Updates the card from a location check. Leaving the office clears the identity check. */
internal fun reducePresence(
    state: HomeState,
    result: AppResult<OfficeProximity, AttendanceError>,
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
    is AppResult.Failure -> if (result.error == AttendanceError.NoOfficeSelected) {
        reduceIdentityCleared(state).copy(
            presence = PresenceStatus.NO_OFFICE,
            presenceMessage = NO_OFFICE_MESSAGE,
            locationIssue = null,
        )
    } else {
        val (issue, message) = when (val error = result.error) {
            AttendanceError.LocationPermissionDenied ->
                LocationIssue.PERMISSION to "Allow location access so the app can confirm you're at the office."
            AttendanceError.PreciseLocationRequired ->
                LocationIssue.PRECISE_LOCATION to "Allow precise location so the app can confirm you're at the office."
            AttendanceError.LocationServicesOff -> LocationIssue.SERVICES_OFF to "Location is turned off on this device."
            is AttendanceError.LocationTooImprecise -> LocationIssue.OTHER to
                "Your location is only accurate to ${error.accuracyMeters.roundToInt()} m. Move near a window or outside."
            AttendanceError.LocationUnavailable ->
                LocationIssue.OTHER to "Couldn't get your location. Move near a window or outside."
            else -> LocationIssue.OTHER to attendanceErrorMessage(error, action = "check in")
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
