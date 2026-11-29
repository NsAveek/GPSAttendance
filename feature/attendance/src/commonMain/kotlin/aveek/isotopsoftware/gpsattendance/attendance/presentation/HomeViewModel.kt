package aveek.isotopsoftware.gpsattendance.attendance.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import aveek.isotopsoftware.gpsattendance.attendance.domain.model.AttendanceRecord
import aveek.isotopsoftware.gpsattendance.attendance.domain.model.CheckInError
import aveek.isotopsoftware.gpsattendance.attendance.domain.usecase.CheckInUseCase
import aveek.isotopsoftware.gpsattendance.attendance.domain.usecase.GetAssignedOfficeUseCase
import aveek.isotopsoftware.gpsattendance.attendance.domain.usecase.ObserveAttendanceUseCase
import aveek.isotopsoftware.gpsattendance.core.result.AppResult
import aveek.isotopsoftware.gpsattendance.core.session.ObserveSignedInUserUseCase
import aveek.isotopsoftware.gpsattendance.core.session.SignedInUser
import aveek.isotopsoftware.gpsattendance.core.time.AppClock
import aveek.isotopsoftware.gpsattendance.core.time.epochMillisToLocalDateTime
import aveek.isotopsoftware.gpsattendance.core.time.millisUntilNextLocalMidnight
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
) {
    val canCheckIn: Boolean get() = !isCheckingIn && !checkedInToday
}

sealed interface HomeIntent {
    data object CheckIn : HomeIntent
}

sealed interface HomeEffect {
    data class ShowMessage(val message: String) : HomeEffect

    /** Location services are off: ask the user to open the device's location settings. */
    data object PromptEnableLocationServices : HomeEffect
}

/** Home screen (MVI): account summary, the Attend button and recent check-ins. */
class HomeViewModel(
    observeSignedInUser: ObserveSignedInUserUseCase,
    observeAttendance: ObserveAttendanceUseCase,
    private val checkInUseCase: CheckInUseCase,
    private val getAssignedOffice: GetAssignedOfficeUseCase,
    private val clock: AppClock,
    private val timeZone: TimeZone = TimeZone.currentSystemDefault(),
) : ViewModel() {

    private val mutableState = MutableStateFlow(HomeState())
    val state: StateFlow<HomeState> = mutableState.asStateFlow()

    private val effectChannel = Channel<HomeEffect>(Channel.BUFFERED)
    val effects: Flow<HomeEffect> = effectChannel.receiveAsFlow()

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
            getAssignedOffice()?.let { office ->
                mutableState.update {
                    it.copy(checkInHint = "Check in when you're within ${office.radiusMeters.roundToInt()} m of ${office.name}.")
                }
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
            HomeIntent.CheckIn -> checkIn()
        }
    }

    private fun checkIn() {
        if (!mutableState.value.canCheckIn) return
        mutableState.update { it.copy(isCheckingIn = true) }
        viewModelScope.launch {
            val effect = try {
                checkInEffect(checkInUseCase(), timeZone)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Unexpected failure (for example from a real location or backend call)
                HomeEffect.ShowMessage("Couldn't record attendance. Please try again.")
            } finally {
                mutableState.update { it.copy(isCheckingIn = false) }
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
): HomeEffect =
    if (result is AppResult.Failure && result.error == CheckInError.LocationServicesOff) {
        HomeEffect.PromptEnableLocationServices
    } else {
        HomeEffect.ShowMessage(checkInMessage(result, timeZone))
    }

internal fun checkInMessage(
    result: AppResult<AttendanceRecord, CheckInError>,
    timeZone: TimeZone,
): String = when (result) {
    is AppResult.Success ->
        "Checked in at ${AttendanceFormatter.timeLabel(result.value.checkedInAtMillis, timeZone)}"
    is AppResult.Failure -> when (val error = result.error) {
        CheckInError.NotSignedIn -> "Sign in to record attendance."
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
