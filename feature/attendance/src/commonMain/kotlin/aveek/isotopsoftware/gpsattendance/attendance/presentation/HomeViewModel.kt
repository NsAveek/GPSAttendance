package aveek.isotopsoftware.gpsattendance.attendance.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import aveek.isotopsoftware.gpsattendance.attendance.domain.model.AttendanceRecord
import aveek.isotopsoftware.gpsattendance.attendance.domain.model.CheckInError
import aveek.isotopsoftware.gpsattendance.attendance.domain.usecase.CheckInUseCase
import aveek.isotopsoftware.gpsattendance.attendance.domain.usecase.ObserveAttendanceUseCase
import aveek.isotopsoftware.gpsattendance.core.result.AppResult
import aveek.isotopsoftware.gpsattendance.core.session.ObserveSignedInUserUseCase
import aveek.isotopsoftware.gpsattendance.core.session.SignedInUser
import aveek.isotopsoftware.gpsattendance.core.time.AppClock
import aveek.isotopsoftware.gpsattendance.core.time.epochMillisToLocalDateTime
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone
import kotlin.math.roundToInt

private const val RECENT_RECORD_COUNT = 5

data class HomeState(
    val userName: String = "",
    val email: String = "",
    val initials: String = "",
    val avatarUrl: String? = null,
    val todayStatus: String = "You haven't checked in today",
    val checkedInToday: Boolean = false,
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
}

/** Home screen (MVI): account summary, the Attend button and recent check-ins. */
class HomeViewModel(
    observeSignedInUser: ObserveSignedInUserUseCase,
    observeAttendance: ObserveAttendanceUseCase,
    private val checkInUseCase: CheckInUseCase,
    private val clock: AppClock,
    private val timeZone: TimeZone = TimeZone.currentSystemDefault(),
) : ViewModel() {

    private val mutableState = MutableStateFlow(HomeState())
    val state: StateFlow<HomeState> = mutableState.asStateFlow()

    private val effectChannel = Channel<HomeEffect>(Channel.BUFFERED)
    val effects: Flow<HomeEffect> = effectChannel.receiveAsFlow()

    init {
        viewModelScope.launch {
            combine(observeSignedInUser(), observeAttendance()) { user, records -> user to records }
                .collect { (user, records) ->
                    mutableState.update { reduceHome(it, user, records, clock.nowMillis(), timeZone) }
                }
        }
    }

    fun onIntent(intent: HomeIntent) {
        when (intent) {
            HomeIntent.CheckIn -> checkIn()
        }
    }

    private fun checkIn() {
        if (!mutableState.value.canCheckIn) return
        mutableState.update { it.copy(isCheckingIn = true) }
        viewModelScope.launch {
            val result = checkInUseCase()
            mutableState.update { it.copy(isCheckingIn = false) }
            effectChannel.send(HomeEffect.ShowMessage(checkInMessage(result, timeZone)))
        }
    }
}

internal fun reduceHome(
    state: HomeState,
    user: SignedInUser?,
    records: List<AttendanceRecord>,
    nowMillis: Long,
    timeZone: TimeZone,
): HomeState {
    val today = epochMillisToLocalDateTime(nowMillis, timeZone).date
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
        CheckInError.LocationUnavailable -> "Couldn't get your location. Please try again."
        is CheckInError.OutsideOffice ->
            "You're ${error.distanceMeters.roundToInt()} m from the office. " +
                "Move within ${error.radiusMeters.roundToInt()} m to check in."
    }
}
