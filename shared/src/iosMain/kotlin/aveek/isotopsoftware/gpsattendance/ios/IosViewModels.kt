package aveek.isotopsoftware.gpsattendance.ios

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelStore
import aveek.isotopsoftware.gpsattendance.attendance.presentation.AttendanceHistoryState
import aveek.isotopsoftware.gpsattendance.attendance.presentation.AttendanceHistoryViewModel
import aveek.isotopsoftware.gpsattendance.attendance.presentation.DayTimelineState
import aveek.isotopsoftware.gpsattendance.attendance.presentation.DayTimelineViewModel
import aveek.isotopsoftware.gpsattendance.attendance.presentation.HomeEffect
import aveek.isotopsoftware.gpsattendance.attendance.presentation.HomeState
import aveek.isotopsoftware.gpsattendance.attendance.presentation.HomeViewModel
import aveek.isotopsoftware.gpsattendance.attendance.presentation.OfficePickerEffect
import aveek.isotopsoftware.gpsattendance.attendance.presentation.OfficePickerState
import aveek.isotopsoftware.gpsattendance.attendance.presentation.OfficePickerViewModel
import aveek.isotopsoftware.gpsattendance.auth.presentation.LoginEffect
import aveek.isotopsoftware.gpsattendance.auth.presentation.LoginState
import aveek.isotopsoftware.gpsattendance.auth.presentation.LoginViewModel
import aveek.isotopsoftware.gpsattendance.profile.presentation.AppState
import aveek.isotopsoftware.gpsattendance.profile.presentation.AppViewModel
import aveek.isotopsoftware.gpsattendance.profile.presentation.ProfileState
import aveek.isotopsoftware.gpsattendance.profile.presentation.ProfileViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import org.koin.core.component.KoinComponent
import org.koin.core.component.get

/*
 * Swift-friendly access to the shared ViewModels. Swift has no Flow support, so each screen
 * subscribes with a typed callback and cancels it when the screen goes away.
 */

/** Swift: `ViewModels.shared.home()` */
object ViewModels : KoinComponent {
    fun app(): AppViewModel = get()
    fun login(): LoginViewModel = get()
    fun home(): HomeViewModel = get()
    fun history(): AttendanceHistoryViewModel = get()
    fun profile(): ProfileViewModel = get()
    fun officePicker(): OfficePickerViewModel = get()
    fun dayTimeline(): DayTimelineViewModel = get()
}

/** A running Flow collection; call [cancel] when the screen is gone. */
class FlowSubscription internal constructor(private val job: Job) {
    fun cancel() = job.cancel()
}

private fun <T> Flow<T>.subscribe(onEach: (T) -> Unit): FlowSubscription =
    FlowSubscription(MainScope().launch { collect { onEach(it) } })

/** Clears a ViewModel (cancels its work) when its SwiftUI screen is dismissed. */
private fun ViewModel.release() {
    ViewModelStore().apply { put("vm", this@release) }.clear()
}

// App
val AppViewModel.currentState: AppState get() = state.value
fun AppViewModel.observeState(onChange: (AppState) -> Unit): FlowSubscription = state.subscribe(onChange)

// Login
val LoginViewModel.currentState: LoginState get() = state.value
fun LoginViewModel.observeState(onChange: (LoginState) -> Unit): FlowSubscription = state.subscribe(onChange)
fun LoginViewModel.observeEffects(onEffect: (LoginEffect) -> Unit): FlowSubscription = effects.subscribe(onEffect)
fun LoginViewModel.dispose() = release()

// Home
val HomeViewModel.currentState: HomeState get() = state.value
fun HomeViewModel.observeState(onChange: (HomeState) -> Unit): FlowSubscription = state.subscribe(onChange)
fun HomeViewModel.observeEffects(onEffect: (HomeEffect) -> Unit): FlowSubscription = effects.subscribe(onEffect)
fun HomeViewModel.dispose() = release()

// History
val AttendanceHistoryViewModel.currentState: AttendanceHistoryState get() = state.value
fun AttendanceHistoryViewModel.observeState(onChange: (AttendanceHistoryState) -> Unit): FlowSubscription =
    state.subscribe(onChange)
fun AttendanceHistoryViewModel.dispose() = release()

// Profile
val ProfileViewModel.currentState: ProfileState get() = state.value
fun ProfileViewModel.observeState(onChange: (ProfileState) -> Unit): FlowSubscription = state.subscribe(onChange)
fun ProfileViewModel.dispose() = release()

// Office picker (Settings › Office)
val OfficePickerViewModel.currentState: OfficePickerState get() = state.value
fun OfficePickerViewModel.observeState(onChange: (OfficePickerState) -> Unit): FlowSubscription =
    state.subscribe(onChange)
fun OfficePickerViewModel.observeEffects(onEffect: (OfficePickerEffect) -> Unit): FlowSubscription =
    effects.subscribe(onEffect)
fun OfficePickerViewModel.dispose() = release()

// Today's timeline
val DayTimelineViewModel.currentState: DayTimelineState get() = state.value
fun DayTimelineViewModel.observeState(onChange: (DayTimelineState) -> Unit): FlowSubscription =
    state.subscribe(onChange)
fun DayTimelineViewModel.dispose() = release()
