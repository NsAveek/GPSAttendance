package aveek.isotopsoftware.gpsattendance.attendance.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import aveek.isotopsoftware.gpsattendance.attendance.domain.model.Office
import aveek.isotopsoftware.gpsattendance.attendance.domain.usecase.GetOfficesUseCase
import aveek.isotopsoftware.gpsattendance.attendance.domain.usecase.ObserveSelectedOfficeUseCase
import aveek.isotopsoftware.gpsattendance.attendance.domain.usecase.SelectOfficeUseCase
import aveek.isotopsoftware.gpsattendance.core.result.AppResult
import aveek.isotopsoftware.gpsattendance.core.text.TextArg
import aveek.isotopsoftware.gpsattendance.core.text.UiText
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/** One office in the picker. */
data class OfficeOptionUi(
    val id: String,
    val name: String,
    /** e.g. "3.1299, 101.6271 · within 100 m" */
    val detail: UiText,
    val isSelected: Boolean,
)

data class OfficePickerState(
    val isLoading: Boolean = true,
    val offices: List<OfficeOptionUi> = emptyList(),
    /** Shown on the Settings row; null until the employee chooses. */
    val selectedOfficeName: String? = null,
    val errorMessage: UiText? = null,
)

sealed interface OfficePickerIntent {
    data class Select(val officeId: String) : OfficePickerIntent
    data object Retry : OfficePickerIntent
}

sealed interface OfficePickerEffect {
    /** Saved: the screen goes back to where it was opened from, which shows the new office. */
    data object OfficeSaved : OfficePickerEffect
    data class ShowMessage(val message: UiText) : OfficePickerEffect
}

/** Settings › Office: the employee chooses the office they check in at. */
class OfficePickerViewModel(
    private val getOffices: GetOfficesUseCase,
    observeSelectedOffice: ObserveSelectedOfficeUseCase,
    private val selectOffice: SelectOfficeUseCase,
) : ViewModel() {

    private val mutableState = MutableStateFlow(OfficePickerState())
    val state: StateFlow<OfficePickerState> = mutableState.asStateFlow()

    private val effectChannel = Channel<OfficePickerEffect>(Channel.BUFFERED)
    val effects: Flow<OfficePickerEffect> = effectChannel.receiveAsFlow()

    private var offices: List<Office> = emptyList()
    private var selectedId: String? = null

    // Declared before init, which starts the first load
    private var loadJob: Job? = null

    init {
        viewModelScope.launch {
            observeSelectedOffice().collect { office ->
                selectedId = office?.id
                mutableState.update {
                    it.copy(selectedOfficeName = office?.name, offices = offices.map { o -> o.toUi(selectedId) })
                }
            }
        }
        load()
    }

    fun onIntent(intent: OfficePickerIntent) {
        when (intent) {
            is OfficePickerIntent.Select -> select(intent.officeId)
            OfficePickerIntent.Retry -> load()
        }
    }

    private fun load() {
        if (loadJob?.isActive == true) return
        mutableState.update { it.copy(isLoading = true, errorMessage = null) }
        loadJob = viewModelScope.launch {
            try {
                when (val result = getOffices()) {
                    is AppResult.Success -> {
                        offices = result.value
                        mutableState.update {
                            it.copy(isLoading = false, offices = offices.map { o -> o.toUi(selectedId) })
                        }
                    }
                    is AppResult.Failure -> mutableState.update {
                        it.copy(isLoading = false, errorMessage = UiText(AttendanceText.ERROR_OFFICES_UNAVAILABLE))
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                mutableState.update { it.copy(isLoading = false, errorMessage = UiText(AttendanceText.ERROR_OFFICES_UNAVAILABLE)) }
            }
        }
    }

    private fun select(officeId: String) {
        val office = offices.firstOrNull { it.id == officeId } ?: return
        viewModelScope.launch {
            val effect = try {
                when (selectOffice(office)) {
                    is AppResult.Success -> OfficePickerEffect.OfficeSaved
                    is AppResult.Failure -> OfficePickerEffect.ShowMessage(UiText(AttendanceText.OFFICE_SAVE_SIGN_IN))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                OfficePickerEffect.ShowMessage(UiText(AttendanceText.OFFICE_SAVE_FAILED))
            }
            effectChannel.send(effect)
        }
    }
}

internal fun Office.toUi(selectedId: String?) = OfficeOptionUi(
    id = id,
    name = name,
    detail = UiText(
        AttendanceText.OFFICE_DETAIL,
        TextArg.Plain(location.latitude.fixed4()),
        TextArg.Plain(location.longitude.fixed4()),
        TextArg.Number(radiusMeters.roundToInt()),
    ),
    isSelected = id == selectedId,
)

/** Four decimal places (about 11 m), without platform-specific formatting. */
internal fun Double.fixed4(): String {
    val scaled = (this * 10_000).roundToLong()
    val sign = if (scaled < 0) "-" else ""
    val whole = abs(scaled) / 10_000
    val fraction = (abs(scaled) % 10_000).toString().padStart(4, '0')
    return "$sign$whole.$fraction"
}
