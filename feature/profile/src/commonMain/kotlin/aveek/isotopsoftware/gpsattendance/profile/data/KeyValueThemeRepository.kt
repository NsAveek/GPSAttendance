package aveek.isotopsoftware.gpsattendance.profile.data

import aveek.isotopsoftware.gpsattendance.core.storage.KeyValueStore
import aveek.isotopsoftware.gpsattendance.profile.domain.ThemeMode
import aveek.isotopsoftware.gpsattendance.profile.domain.ThemeRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

private const val THEME_MODE_KEY = "theme_mode"

/** Saves the theme choice, so it survives app restarts. */
class KeyValueThemeRepository(private val store: KeyValueStore) : ThemeRepository {
    private val mode = MutableStateFlow(
        ThemeMode.entries.firstOrNull { it.name == store.getString(THEME_MODE_KEY) } ?: ThemeMode.SYSTEM
    )
    override val themeMode: StateFlow<ThemeMode> = mode.asStateFlow()

    override fun setThemeMode(mode: ThemeMode) {
        store.putString(THEME_MODE_KEY, mode.name)
        this.mode.value = mode
    }
}
