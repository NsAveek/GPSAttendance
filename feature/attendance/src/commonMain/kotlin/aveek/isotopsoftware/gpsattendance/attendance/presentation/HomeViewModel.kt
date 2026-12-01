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
import aveek.isotopsoftware.gpsattendance.attendance.domain.usecase.CloseFinishedDaysUseCase
import aveek.isotopsoftware.gpsattendance.attendance.domain.usecase.PresenceTracking
import aveek.isotopsoftware.gpsattendance.attendance.domain.usecase.SyncPresenceTrackingUseCase
import aveek.isotopsoftware.gpsattendance.attendance.domain.usecase.IDENTITY_CONFIRMATION_VALID_MILLIS
import aveek.isotopsoftware.gpsattendance.attendance.domain.usecase.ObserveAttendanceUseCase
import aveek.isotopsoftware.gpsattendance.attendance.domain.usecase.ObserveSelectedOfficeUseCase
import aveek.isotopsoftware.gpsattendance.attendance.domain.usecase.OfficeProximity
import aveek.isotopsoftware.gpsattendance.attendance.domain.usecase.isIdentityConfirmationValid
import aveek.isotopsoftware.gpsattendance.core.result.AppResult
import aveek.isotopsoftware.gpsattendance.core.session.ObserveSignedInUserUseCase
import aveek.isotopsoftware.gpsattendance.core.session.SignedInUser
import aveek.isotopsoftware.gpsattendance.core.text.TextArg
import aveek.isotopsoftware.gpsattendance.core.text.UiText
import aveek.isotopsoftware.gpsattendance.core.time.AppClock
import aveek.isotopsoftware.gpsattendance.core.time.epochMillisToLocalDateTime
import aveek.isotopsoftware.gpsattendance.core.time.minuteTicks
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.roundToInt

private const val RECENT_RECORD_COUNT = 5

/** While Home is visible, re-check the location this often so the card lights up on arrival. */
private const val PRESENCE_POLL_INTERVAL_MILLIS = 30_000L

private val CHECKING_LOCATION_MESSAGE = UiText(AttendanceText.CHECKING_LOCATION)
private val NO_OFFICE_MESSAGE = UiText(AttendanceText.NO_OFFICE_CHOSEN)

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

/** The colour family of Home's status, the same in every layout. */
enum class StatusTone {
    /** Not checked in yet: checking, no office, away from the office, not verified. */
    NEUTRAL,

    /** A location problem the employee has to fix. */
    PROBLEM,

    /** At the office with identity confirmed: Attend is enabled. */
    READY,
    IN_OFFICE,
    AWAY,

    /** Checked out: done for today. */
    DONE,
}

/** How a fingerprint / Face ID / screen-lock check ended without success. */
enum class IdentityFailure { CANCELLED, UNAVAILABLE, FAILED }

data class HomeState(
    val userName: String = "",
    val email: String = "",
    val initials: String = "",
    val avatarUrl: String? = null,
    val officeName: String? = null,
    val todayStatus: UiText = UiText(AttendanceText.TODAY_NOT_CHECKED_IN),
    val checkedInToday: Boolean = false,
    /** Checked out of today's record; the card is done until midnight. */
    val checkedOutToday: Boolean = false,
    /** "Attend unlocks within 100 m of …"; null until an office is chosen. */
    val checkInHint: UiText? = null,
    val isCheckingIn: Boolean = false,
    val isCheckingOut: Boolean = false,
    val recentRecords: List<AttendanceRecordUi> = emptyList(),
    val presence: PresenceStatus = PresenceStatus.CHECKING,
    val presenceMessage: UiText = CHECKING_LOCATION_MESSAGE,
    val locationIssue: LocationIssue? = null,
    val isRefreshingPresence: Boolean = false,
    val identityVerified: Boolean = false,
    /** When the identity check last succeeded; the check-in rule decides if it is still valid. */
    val identityConfirmedAtMillis: Long? = null,
    /** Today's in-office and away time; null until checked in. */
    val timeline: DayTimelineUi? = null,
    /** Checked in and currently outside the office radius. */
    val isAwayFromOffice: Boolean = false,
    val checkedInAtMillis: Long? = null,
    val checkedOutAtMillis: Long? = null,
    /** When the employee last arrived or left, after check-in (for "In office since 13:36"). */
    val presenceSinceMillis: Long? = null,
    val presenceTracking: PresenceTracking = PresenceTracking.OFF,
) {
    /** Shown on the timeline card while time away can't be counted. */
    val trackingNotice: UiText?
        get() = when {
            !checkedInToday || checkedOutToday -> null
            presenceTracking == PresenceTracking.NEEDS_BACKGROUND_PERMISSION -> UiText(AttendanceText.TRACKING_NEEDS_PERMISSION)
            presenceTracking == PresenceTracking.UNAVAILABLE -> UiText(AttendanceText.TRACKING_UNAVAILABLE)
            else -> null
        }

    val statusTone: StatusTone
        get() = when {
            checkedOutToday -> StatusTone.DONE
            checkedInToday && isAwayFromOffice -> StatusTone.AWAY
            checkedInToday -> StatusTone.IN_OFFICE
            isReadyToCheckIn -> StatusTone.READY
            presence == PresenceStatus.LOCATION_PROBLEM -> StatusTone.PROBLEM
            else -> StatusTone.NEUTRAL
        }

    /** One line for Home's status chip or card, e.g. "In office since 13:36". */
    val statusTitle: UiText
        get() = when (statusTone) {
            StatusTone.DONE -> checkedOutAtMillis
                ?.let { UiText(AttendanceText.STATUS_CHECKED_OUT_AT, TextArg.Time(it)) } ?: todayStatus
            StatusTone.AWAY -> presenceSinceMillis
                ?.let { UiText(AttendanceText.STATUS_AWAY_SINCE, TextArg.Time(it)) } ?: todayStatus
            StatusTone.IN_OFFICE -> presenceSinceMillis
                ?.let { UiText(AttendanceText.STATUS_IN_OFFICE_SINCE, TextArg.Time(it)) } ?: todayStatus
            StatusTone.READY -> UiText(AttendanceText.STATUS_READY)
            StatusTone.NEUTRAL, StatusTone.PROBLEM -> presenceMessage
        }

    /** A second line under the status: the check-in time once checked in, else the radius hint. */
    val statusDetail: UiText?
        get() = if (checkedInToday) {
            checkedInAtMillis?.let { UiText(AttendanceText.STATUS_CHECKED_IN_AT, TextArg.Time(it)) }
        } else {
            checkInHint
        }

    /** The notice comes with a button that asks for "Allow all the time" / "Always". */
    val needsBackgroundLocation: Boolean
        get() = trackingNotice != null && presenceTracking == PresenceTracking.NEEDS_BACKGROUND_PERMISSION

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

    val primaryActionLabel: UiText
        get() = UiText(
            when (primaryAction) {
                HomeAction.ATTEND -> AttendanceText.ACTION_ATTEND
                HomeAction.CHECK_OUT -> AttendanceText.ACTION_CHECK_OUT
                HomeAction.VERIFY_IDENTITY -> AttendanceText.ACTION_VERIFY_IDENTITY
                HomeAction.CHECK_AGAIN -> AttendanceText.ACTION_CHECK_AGAIN
                HomeAction.ALLOW_LOCATION -> if (locationIssue == LocationIssue.PRECISE_LOCATION) {
                    AttendanceText.ACTION_ALLOW_PRECISE_LOCATION
                } else {
                    AttendanceText.ACTION_ALLOW_LOCATION
                }
                HomeAction.TURN_ON_LOCATION -> AttendanceText.ACTION_TURN_ON_LOCATION
                HomeAction.CHOOSE_OFFICE -> AttendanceText.ACTION_CHOOSE_OFFICE
                HomeAction.NO_ACTION ->
                    if (checkedOutToday) AttendanceText.ACTION_DONE_FOR_TODAY else AttendanceText.ACTION_ATTEND
            }
        )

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

    /** The background-location question was answered (or Settings closed): check tracking again. */
    data object RefreshTracking : HomeIntent
}

sealed interface HomeEffect {
    data class ShowMessage(val message: UiText) : HomeEffect

    /** Location services are off: ask the user to open the device's location settings. */
    data object PromptEnableLocationServices : HomeEffect

    /** Show the platform's fingerprint / Face ID sheet, then send the result as an intent. */
    data object RequestIdentityVerification : HomeEffect

    /**
     * Just checked in, and time away can't be counted yet: explain why "Allow all the time" /
     * "Always" is needed, then ask for it, then send [HomeIntent.RefreshTracking].
     */
    data object ExplainBackgroundLocation : HomeEffect
}

/**
 * Home screen (MVI). While Home is visible it checks the employee's location against the office
 * they chose; on arrival it asks for fingerprint / Face ID, and only then enables Attend. After the
 * check-in, Checkout is enabled until the employee checks out or the day ends at midnight, when
 * the card starts over. From check-in to check-out the OS geofence counts time away from the office,
 * shown as today's timeline.
 */
class HomeViewModel(
    observeSignedInUser: ObserveSignedInUserUseCase,
    observeAttendance: ObserveAttendanceUseCase,
    observeSelectedOffice: ObserveSelectedOfficeUseCase,
    private val checkInUseCase: CheckInUseCase,
    private val checkOutUseCase: CheckOutUseCase,
    private val checkOfficeProximity: CheckOfficeProximityUseCase,
    private val closeFinishedDays: CloseFinishedDaysUseCase,
    private val syncPresenceTracking: SyncPresenceTrackingUseCase,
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
    private var lastDay: LocalDate? = null
    private var lastUserId: String? = null

    init {
        viewModelScope.launch {
            // The time is an input too: "today" rolls over at midnight and the timeline's "now" moves
            combine(
                observeSignedInUser(),
                observeAttendance(),
                clock.minuteTicks(),
                observeSelectedOffice(),
            ) { user, records, now, office -> HomeInputs(user, records, now, office) }
                .collect { inputs ->
                    val before = mutableState.value
                    mutableState.update { reduceHome(it, inputs.user, inputs.records, inputs.nowMillis, inputs.office, timeZone) }
                    // On sign-in and at midnight: close past days left open, then watch (or stop
                    // watching) the office for today
                    val day = epochMillisToLocalDateTime(inputs.nowMillis, timeZone).date
                    if (inputs.user != null && (inputs.user.id != lastUserId || day != lastDay)) {
                        lastUserId = inputs.user.id
                        lastDay = day
                        startNewDay()
                    }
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
        val nowMillis: Long,
        val office: Office?,
    )

    private fun startNewDay() {
        viewModelScope.launch {
            // A failure is tried again at the next start or midnight; the backend will do this itself
            closeFinishedDays()
            syncTracking()
        }
    }

    /**
     * Matches the OS geofence to today's record (on from check-in to check-out).
     * @param explainIfNeeded after a check-in, explain and ask for background location if missing.
     */
    private fun syncTracking(explainIfNeeded: Boolean = false) {
        viewModelScope.launch {
            val tracking = syncPresenceTracking()
            mutableState.update { it.copy(presenceTracking = tracking) }
            if (explainIfNeeded && tracking == PresenceTracking.NEEDS_BACKGROUND_PERMISSION) {
                effectChannel.send(HomeEffect.ExplainBackgroundLocation)
            }
        }
    }

    fun onIntent(intent: HomeIntent) {
        when (intent) {
            HomeIntent.ScreenVisible -> {
                isScreenVisible = true
                // Coming back from Settings may have changed the background permission
                if (mutableState.value.checkedInToday) syncTracking()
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
            HomeIntent.RefreshTracking -> syncTracking()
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
            IdentityFailure.UNAVAILABLE -> UiText(AttendanceText.IDENTITY_UNAVAILABLE)
            IdentityFailure.FAILED -> UiText(AttendanceText.IDENTITY_FAILED)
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
                checkInEffect(result)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Unexpected failure (for example from a real location or backend call)
                HomeEffect.ShowMessage(UiText(AttendanceText.CHECK_IN_FAILED))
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
                // Start counting time away from the office
                syncTracking(explainIfNeeded = true)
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
                val result = checkOutUseCase()
                // The day is over: stop watching the office
                if (result is AppResult.Success) syncTracking()
                checkOutEffect(result)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                HomeEffect.ShowMessage(UiText(AttendanceText.CHECK_OUT_FAILED))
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
    nowMillis: Long,
    office: Office?,
    timeZone: TimeZone,
): HomeState {
    val today = epochMillisToLocalDateTime(nowMillis, timeZone).date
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
        checkInHint = office?.let {
            UiText(AttendanceText.CHECK_IN_HINT, TextArg.Number(it.radiusMeters.roundToInt()), TextArg.Plain(it.name))
        },
        checkedInToday = todayRecord != null,
        checkedOutToday = todayRecord?.isCheckedOut == true,
        todayStatus = todayStatus(todayRecord),
        timeline = todayRecord?.let { buildDayTimeline(it, nowMillis, timeZone) },
        isAwayFromOffice = todayRecord != null && !todayRecord.isCheckedOut && todayRecord.isAway,
        checkedInAtMillis = todayRecord?.checkedInAtMillis,
        checkedOutAtMillis = todayRecord?.checkedOutAtMillis,
        presenceSinceMillis = todayRecord?.let { it.presence.maxOfOrNull { event -> event.atMillis } ?: it.checkedInAtMillis },
        recentRecords = records.take(RECENT_RECORD_COUNT).map { AttendanceFormatter.toUi(it) },
    )
}

private fun todayStatus(record: AttendanceRecord?): UiText {
    if (record == null) return UiText(AttendanceText.TODAY_NOT_CHECKED_IN)
    val checkIn = TextArg.Time(record.checkedInAtMillis)
    val checkedOutAt = record.checkedOutAtMillis
    return when {
        checkedOutAt != null && record.autoCheckOut != null ->
            UiText(AttendanceText.TODAY_AUTO_CHECKED_OUT, checkIn, TextArg.Time(checkedOutAt))
        checkedOutAt != null -> UiText(AttendanceText.TODAY_CHECKED_OUT, checkIn, TextArg.Time(checkedOutAt))
        record.isAway -> UiText(
            AttendanceText.TODAY_AWAY,
            TextArg.Time(record.presence.last().atMillis),
            TextArg.Plain(record.office.name),
        )
        else -> UiText(AttendanceText.TODAY_CHECKED_IN, checkIn, TextArg.Plain(record.office.name))
    }
}

/** What the screen should do after a check-in attempt. */
internal fun checkInEffect(result: AppResult<AttendanceRecord, AttendanceError>): HomeEffect = when {
    result is AppResult.Failure && result.error == AttendanceError.LocationServicesOff ->
        HomeEffect.PromptEnableLocationServices
    // The confirmation expired: ask for fingerprint / Face ID again instead of a dead-end message
    result is AppResult.Failure && result.error == AttendanceError.IdentityNotConfirmed ->
        HomeEffect.RequestIdentityVerification
    else -> HomeEffect.ShowMessage(checkInMessage(result))
}

internal fun checkInMessage(result: AppResult<AttendanceRecord, AttendanceError>): UiText = when (result) {
    is AppResult.Success -> UiText(AttendanceText.CHECKED_IN_AT, TextArg.Time(result.value.checkedInAtMillis))
    is AppResult.Failure -> attendanceErrorMessage(result.error, checkingOut = false)
}

/** What the screen should do after a check-out attempt. */
internal fun checkOutEffect(result: AppResult<AttendanceRecord, AttendanceError>): HomeEffect = when (result) {
    is AppResult.Success -> HomeEffect.ShowMessage(
        result.value.checkOut?.let { UiText(AttendanceText.CHECKED_OUT_AT, TextArg.Time(it.atMillis)) }
            ?: UiText(AttendanceText.CHECKED_OUT)
    )
    is AppResult.Failure ->
        if (result.error == AttendanceError.LocationServicesOff) {
            HomeEffect.PromptEnableLocationServices
        } else {
            HomeEffect.ShowMessage(attendanceErrorMessage(result.error, checkingOut = true))
        }
}

/** The message for an error; some sentences end in "to check in" or "to check out". */
internal fun attendanceErrorMessage(error: AttendanceError, checkingOut: Boolean): UiText {
    fun pick(checkIn: AttendanceText, checkOut: AttendanceText) = UiText(if (checkingOut) checkOut else checkIn)
    return when (error) {
        AttendanceError.NotSignedIn -> UiText(AttendanceText.ERROR_NOT_SIGNED_IN)
        AttendanceError.OfficesUnavailable -> UiText(AttendanceText.ERROR_OFFICES_UNAVAILABLE)
        AttendanceError.BackendUnavailable -> UiText(AttendanceText.ERROR_BACKEND_UNAVAILABLE)
        AttendanceError.NoOfficeSelected ->
            pick(AttendanceText.ERROR_NO_OFFICE_CHECK_IN, AttendanceText.ERROR_NO_OFFICE_CHECK_OUT)
        AttendanceError.IdentityNotConfirmed -> UiText(AttendanceText.ERROR_IDENTITY_NOT_CONFIRMED)
        AttendanceError.AlreadyCheckedInToday -> UiText(AttendanceText.ERROR_ALREADY_CHECKED_IN)
        AttendanceError.NotCheckedInToday -> UiText(AttendanceText.ERROR_NOT_CHECKED_IN)
        AttendanceError.AlreadyCheckedOutToday -> UiText(AttendanceText.ERROR_ALREADY_CHECKED_OUT)
        AttendanceError.LocationPermissionDenied ->
            pick(AttendanceText.ERROR_PERMISSION_CHECK_IN, AttendanceText.ERROR_PERMISSION_CHECK_OUT)
        AttendanceError.LocationUnavailable -> UiText(AttendanceText.ERROR_LOCATION_UNAVAILABLE)
        AttendanceError.PreciseLocationRequired ->
            pick(AttendanceText.ERROR_PRECISE_CHECK_IN, AttendanceText.ERROR_PRECISE_CHECK_OUT)
        AttendanceError.LocationServicesOff ->
            pick(AttendanceText.ERROR_SERVICES_OFF_CHECK_IN, AttendanceText.ERROR_SERVICES_OFF_CHECK_OUT)
        AttendanceError.MockLocationDetected ->
            pick(AttendanceText.ERROR_MOCK_LOCATION_CHECK_IN, AttendanceText.ERROR_MOCK_LOCATION_CHECK_OUT)
        is AttendanceError.LocationTooImprecise ->
            UiText(AttendanceText.ERROR_TOO_IMPRECISE, TextArg.Number(error.accuracyMeters.roundToInt()))
        is AttendanceError.OutsideOffice -> UiText(
            AttendanceText.ERROR_OUTSIDE_OFFICE,
            TextArg.Number(error.distanceMeters.roundToInt()),
            TextArg.Number(error.radiusMeters.roundToInt()),
        )
    }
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
                presenceMessage = UiText(AttendanceText.PRESENCE_AT_OFFICE, TextArg.Plain(proximity.office.name)),
                locationIssue = null,
            )
        } else {
            reduceIdentityCleared(state).copy(
                presence = PresenceStatus.AWAY,
                presenceMessage = UiText(
                    AttendanceText.PRESENCE_AWAY,
                    TextArg.Number(proximity.distanceMeters.roundToInt()),
                    TextArg.Plain(proximity.office.name),
                ),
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
                LocationIssue.PERMISSION to UiText(AttendanceText.PRESENCE_PERMISSION)
            AttendanceError.PreciseLocationRequired ->
                LocationIssue.PRECISE_LOCATION to UiText(AttendanceText.PRESENCE_PRECISE_LOCATION)
            AttendanceError.LocationServicesOff -> LocationIssue.SERVICES_OFF to UiText(AttendanceText.PRESENCE_SERVICES_OFF)
            is AttendanceError.LocationTooImprecise -> LocationIssue.OTHER to
                UiText(AttendanceText.PRESENCE_TOO_IMPRECISE, TextArg.Number(error.accuracyMeters.roundToInt()))
            AttendanceError.LocationUnavailable -> LocationIssue.OTHER to UiText(AttendanceText.PRESENCE_UNAVAILABLE)
            else -> LocationIssue.OTHER to attendanceErrorMessage(error, checkingOut = false)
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
