package aveek.isotopsoftware.gpsattendance.attendance.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import aveek.isotopsoftware.gpsattendance.attendance.domain.recordOn
import aveek.isotopsoftware.gpsattendance.attendance.domain.usecase.ObserveAttendanceUseCase
import aveek.isotopsoftware.gpsattendance.core.text.TextArg
import aveek.isotopsoftware.gpsattendance.core.text.UiText
import aveek.isotopsoftware.gpsattendance.core.time.AppClock
import aveek.isotopsoftware.gpsattendance.core.time.epochMillisToLocalDateTime
import aveek.isotopsoftware.gpsattendance.core.time.minuteTicks
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone

data class DayTimelineState(
    /** e.g. "Tue, 1 Dec 2026" */
    val dateLabel: UiText? = null,
    /** Null until the employee has checked in today. */
    val timeline: DayTimelineUi? = null,
) {
    val isEmpty: Boolean get() = timeline == null
}

/** Today's detailed timeline: check-in, each time away and back, and check-out. No user actions. */
class DayTimelineViewModel(
    observeAttendance: ObserveAttendanceUseCase,
    clock: AppClock,
    private val timeZone: TimeZone = TimeZone.currentSystemDefault(),
) : ViewModel() {

    private val mutableState = MutableStateFlow(DayTimelineState())
    val state: StateFlow<DayTimelineState> = mutableState.asStateFlow()

    init {
        viewModelScope.launch {
            combine(observeAttendance(), clock.minuteTicks()) { records, now ->
                val today = epochMillisToLocalDateTime(now, timeZone).date
                DayTimelineState(
                    dateLabel = UiText(AttendanceText.RECORD_DATE, TextArg.Date(now)),
                    timeline = records.recordOn(today, timeZone)?.let { buildDayTimeline(it, now, timeZone) },
                )
            }.collect { mutableState.value = it }
        }
    }
}
