package aveek.isotopsoftware.gpsattendance.attendance.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import aveek.isotopsoftware.gpsattendance.attendance.domain.usecase.ObserveAttendanceUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone

data class AttendanceHistoryState(
    val records: List<AttendanceRecordUi> = emptyList(),
) {
    val isEmpty: Boolean get() = records.isEmpty()
}

/** Full attendance history for the signed-in employee, newest first. No user actions yet. */
class AttendanceHistoryViewModel(
    observeAttendance: ObserveAttendanceUseCase,
    private val timeZone: TimeZone = TimeZone.currentSystemDefault(),
) : ViewModel() {

    private val mutableState = MutableStateFlow(AttendanceHistoryState())
    val state: StateFlow<AttendanceHistoryState> = mutableState.asStateFlow()

    init {
        viewModelScope.launch {
            observeAttendance().collect { records ->
                mutableState.update { it.copy(records = records.map { record -> AttendanceFormatter.toUi(record, timeZone) }) }
            }
        }
    }
}
