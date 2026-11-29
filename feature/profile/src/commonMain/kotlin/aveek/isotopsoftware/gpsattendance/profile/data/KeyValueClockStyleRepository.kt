package aveek.isotopsoftware.gpsattendance.profile.data

import aveek.isotopsoftware.gpsattendance.core.storage.KeyValueStore
import aveek.isotopsoftware.gpsattendance.profile.domain.ClockStyle
import aveek.isotopsoftware.gpsattendance.profile.domain.ClockStyleRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

private const val CLOCK_STYLE_KEY = "clock_style"

/** Saves the clock style, so it survives app restarts. Digital by default. */
class KeyValueClockStyleRepository(private val store: KeyValueStore) : ClockStyleRepository {
    private val style = MutableStateFlow(
        ClockStyle.entries.firstOrNull { it.name == store.getString(CLOCK_STYLE_KEY) } ?: ClockStyle.DIGITAL
    )
    override val clockStyle: StateFlow<ClockStyle> = style.asStateFlow()

    override fun setClockStyle(style: ClockStyle) {
        store.putString(CLOCK_STYLE_KEY, style.name)
        this.style.value = style
    }
}
